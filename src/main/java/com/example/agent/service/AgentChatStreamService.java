package com.example.agent.service;

import com.example.agent.config.AgentChatProperties;
import com.example.agent.config.LlmChatOptionsFactory;
import com.example.agent.dto.ChatStreamPayload;
import com.example.agent.tools.AgentTools;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话 SSE 流式输出：LLM 路径真流式；FAQ/缓存/思考模式分块推送完整文本。
 */
@Service
public class AgentChatStreamService {

    private static final Logger log = LoggerFactory.getLogger(AgentChatStreamService.class);
    private static final int PSEUDO_CHUNK_SIZE = 6;

    private final ChatClient chatClient;
    private final AgentTools agentTools;
    private final RepeatedQuestionCacheService questionCacheService;
    private final ReflectiveAgentService reflectiveAgentService;
    private final AgentChatProperties chatProperties;
    private final KnowledgeFastPathService knowledgeFastPathService;
    private final ChatIntentDetector chatIntentDetector;
    private final AgentTraceService agentTraceService;
    private final StrictKnowledgeAnswerService strictKnowledgeAnswerService;
    private final LlmChatOptionsFactory llmChatOptionsFactory;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AgentChatStreamService(ChatClient chatClient,
                                  AgentTools agentTools,
                                  RepeatedQuestionCacheService questionCacheService,
                                  ReflectiveAgentService reflectiveAgentService,
                                  AgentChatProperties chatProperties,
                                  KnowledgeFastPathService knowledgeFastPathService,
                                  ChatIntentDetector chatIntentDetector,
                                  AgentTraceService agentTraceService,
                                  StrictKnowledgeAnswerService strictKnowledgeAnswerService,
                                  LlmChatOptionsFactory llmChatOptionsFactory) {
        this.chatClient = chatClient;
        this.agentTools = agentTools;
        this.questionCacheService = questionCacheService;
        this.reflectiveAgentService = reflectiveAgentService;
        this.chatProperties = chatProperties;
        this.knowledgeFastPathService = knowledgeFastPathService;
        this.chatIntentDetector = chatIntentDetector;
        this.agentTraceService = agentTraceService;
        this.strictKnowledgeAnswerService = strictKnowledgeAnswerService;
        this.llmChatOptionsFactory = llmChatOptionsFactory;
    }

    public Flux<ServerSentEvent<String>> streamChat(String userMessage, String conversationId, boolean thinkMode) {
        long start = System.currentTimeMillis();
        agentTraceService.beginRun(conversationId, userMessage, thinkMode);
        var intentResult = chatIntentDetector.classifyDetailed(userMessage);
        agentTraceService.recordIntent(intentResult);

        var strict = strictKnowledgeAnswerService.tryAnswerStrict(userMessage, conversationId);
        if (strict.isPresent()) {
            log.info("流式 strict-knowledge intent={} {}ms", intentResult.intent(), System.currentTimeMillis() - start);
            return streamFullText("strict-knowledge", strict.get(), start);
        }

        if (thinkMode) {
            return streamReflective(userMessage, conversationId, intentResult.intent().name(), start);
        }

        if (chatProperties.isFastKnowledgeEnabled() && !intentResult.needsTools()) {
            var fast = knowledgeFastPathService.tryAnswer(userMessage, conversationId);
            if (fast.isPresent()) {
                log.info("流式 fast-knowledge intent={} {}ms", intentResult.intent(), System.currentTimeMillis() - start);
                return streamFullText("fast-knowledge", fast.get(), start);
            }
        }

        return streamDirectLlm(userMessage, conversationId, start);
    }

    private Flux<ServerSentEvent<String>> streamReflective(String userMessage,
                                                            String conversationId,
                                                            String intent,
                                                            long start) {
        return Flux.concat(
                        Flux.just(sse("meta", "reflective", "思考中，请稍候…")),
                        Mono.fromCallable(() -> reflectiveAgentService.chat(userMessage, conversationId))
                                .subscribeOn(Schedulers.boundedElastic())
                                .flatMapMany(text -> pseudoDeltaFlux("reflective", text))
                                .doOnComplete(() -> log.info("流式 thinkMode=on reflective intent={} {}ms",
                                        intent, System.currentTimeMillis() - start)))
                .concatWith(Flux.defer(() -> Flux.just(sse("done", "reflective", ""))));
    }

    private Flux<ServerSentEvent<String>> streamDirectLlm(String userMessage, String conversationId, long start) {
        if (StringUtils.hasText(userMessage) && !chatProperties.isStrictKnowledgeAccuracy()) {
            var cached = questionCacheService.getChatAnswer(userMessage);
            if (cached.isPresent()) {
                return streamFullText("chat-cache", cached.get(), start);
            }
        }

        StringBuilder buffer = new StringBuilder();
        return Flux.concat(
                        Flux.just(sse("meta", "direct", "生成中…")),
                        chatClient.prompt()
                                .user(userMessage)
                                .options(llmChatOptionsFactory.chatOptions())
                                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                                .tools(agentTools)
                                .stream()
                                .content()
                                .map(chunk -> {
                                    buffer.append(chunk);
                                    return sse("delta", "direct", chunk);
                                }))
                .concatWith(Flux.defer(() -> {
                    String reply = buffer.toString();
                    if (StringUtils.hasText(userMessage) && StringUtils.hasText(reply)
                            && !chatProperties.isStrictKnowledgeAccuracy()) {
                        questionCacheService.putChatAnswer(userMessage, reply);
                    }
                    agentTraceService.endRun("ok", reply);
                    log.info("流式 direct LLM {}ms", System.currentTimeMillis() - start);
                    return Flux.just(sse("done", "direct", ""));
                }))
                .onErrorResume(e -> {
                    agentTraceService.endRun("error", e.getMessage());
                    return Flux.just(sse("error", "direct", e.getMessage() != null ? e.getMessage() : "流式调用失败"));
                });
    }

    private Flux<ServerSentEvent<String>> streamFullText(String path, String text, long start) {
        return Flux.concat(
                        Flux.just(sse("meta", path, "")),
                        pseudoDeltaFlux(path, text))
                .concatWith(Flux.defer(() -> {
                    agentTraceService.endRun(path, text);
                    log.info("流式 {} {}ms", path, System.currentTimeMillis() - start);
                    return Flux.just(sse("done", path, ""));
                }));
    }

    private Flux<ServerSentEvent<String>> pseudoDeltaFlux(String path, String text) {
        if (!StringUtils.hasText(text)) {
            return Flux.empty();
        }
        List<String> chunks = splitChunks(text, PSEUDO_CHUNK_SIZE);
        return Flux.fromIterable(chunks).map(chunk -> sse("delta", path, chunk));
    }

    static List<String> splitChunks(String text, int size) {
        List<String> chunks = new ArrayList<>();
        for (int i = 0; i < text.length(); i += size) {
            chunks.add(text.substring(i, Math.min(i + size, text.length())));
        }
        return chunks;
    }

    private ServerSentEvent<String> sse(String type, String path, String content) {
        try {
            String json = objectMapper.writeValueAsString(new ChatStreamPayload(type, path, content));
            return ServerSentEvent.<String>builder().data(json).build();
        } catch (JsonProcessingException e) {
            return ServerSentEvent.<String>builder()
                    .data("{\"type\":\"error\",\"path\":\"\",\"content\":\"序列化失败\"}")
                    .build();
        }
    }
}
