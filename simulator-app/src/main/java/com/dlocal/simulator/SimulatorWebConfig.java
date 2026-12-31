package com.dlocal.simulator;

import com.dlocal.simulator.service.SimulatorEngine;
import com.dlocal.simulator.service.SimulatorMetrics;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableWebMvc
@ComponentScan(basePackages = "com.dlocal.simulator.web")
public class SimulatorWebConfig implements WebMvcConfigurer {

    @Bean
    public SimulatorMetrics simulatorMetrics() {
        return new SimulatorMetrics();
    }

    @Bean(destroyMethod = "shutdown")
    public SimulatorEngine simulatorEngine(SimulatorMetrics metrics) {
        return new SimulatorEngine(metrics);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**").addResourceLocations("classpath:/static/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }
}
