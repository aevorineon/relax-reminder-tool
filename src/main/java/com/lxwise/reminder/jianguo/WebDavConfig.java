package com.lxwise.reminder.jianguo;

/**
 * WebDav配置类
 */
public class WebDavConfig {

    private String baseUrl;
    private String username;
    private String password;
    private int timeout = 30;

    public WebDavConfig(String baseUrl,String username,String password){
        this.baseUrl = baseUrl;
        this.username = username;
        this.password = password;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public int getTimeout() {
        return timeout;
    }
}