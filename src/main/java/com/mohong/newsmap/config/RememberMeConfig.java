package com.mohong.newsmap.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.rememberme.InMemoryTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

/**
 * Remember-Me 配置：显式暴露 RememberMeServices bean。
 *
 * Spring Security 6 在 HttpSecurity.rememberMe() 内部创建 RememberMeServices，
 * 但不会注册为 Spring bean，因此无法通过 @Autowired 注入到 Controller 中。
 * 此处显式创建 bean，使 AuthController 可以复用同一个 RememberMeServices 实例。
 */
@Configuration
public class RememberMeConfig {

    @Value("${security.remember-me.key:PRTS_REMEMBER_CHANGE_THIS_IN_PRODUCTION}")
    private String rememberMeKey;

    @Bean
    public PersistentTokenRepository persistentTokenRepository() {
        return new InMemoryTokenRepositoryImpl();
    }

    @Bean
    public RememberMeServices rememberMeServices(
            UserDetailsService userDetailsService,
            PersistentTokenRepository tokenRepository) {
        PersistentTokenBasedRememberMeServices services =
                new PersistentTokenBasedRememberMeServices(
                        rememberMeKey, userDetailsService, tokenRepository);
        services.setParameter("remember-me");
        services.setCookieName("remember-me");
        services.setTokenValiditySeconds(7 * 24 * 60 * 60); // 7 天
        return services;
    }
}