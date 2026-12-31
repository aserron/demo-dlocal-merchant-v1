package com.dlocal.merchant.infrastructure.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@Configuration
@EnableWebMvc
@ComponentScan(basePackages = "com.dlocal.merchant.infrastructure.adapter.in.rest")
public class MerchantWebConfig {
}
