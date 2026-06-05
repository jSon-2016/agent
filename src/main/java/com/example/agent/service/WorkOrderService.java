package com.example.agent.service;

import com.example.agent.entity.WorkOrder;
import com.example.agent.repository.WorkOrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 工单持久化服务。
 * <p>
 * 对 {@link WorkOrder} 实体提供简单的保存封装，供其它模块或测试使用。
 * </p>
 */
@Service
public class WorkOrderService {

    /** 工单数据访问 */
    @Autowired
    private WorkOrderRepository workOrderRepository;

    /**
     * 保存或更新工单实体。
     *
     * @param workOrder 工单实体
     * @return 持久化后的实体（含生成 ID 等）
     */
    public WorkOrder save(WorkOrder workOrder) {
        return workOrderRepository.save(workOrder);
    }
}
