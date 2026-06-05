package com.example.agent.entity;

import jakarta.persistence.*;
import lombok.Data;

/**
 * 用户实体。
 * <p>
 * 映射数据库表 {@code t_user}，存储用户标识与角色信息，用于权限控制。
 * </p>
 */
@Data
@Entity
@Table(name = "t_user")
public class User {

    /** 主键，数据库自增 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 业务用户 ID（对外唯一标识） */
    private String userId;

    /** 用户角色：USER（普通用户）、VIP（会员）、ADMIN（管理员） */
    private String role;

    /** BCrypt 加密密码 */
    @Column(nullable = false, length = 100)
    private String password;
}
