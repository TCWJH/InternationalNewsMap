package com.mohong.newsmap.dto;

/**
 * 修改用户信息请求 DTO
 * 所有字段可选，仅非 null 字段会被更新。
 */
public class UpdateProfileRequest {

    /** 邮箱（传空字符串表示清除） */
    private String email;

    /** 手机号（传空字符串表示清除） */
    private String phone;

    /** 地址 */
    private String address;

    /** 头像 URL */
    private String avatarUrl;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
}
