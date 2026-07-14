package com.back.stock2gether.infra.kis.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class KisConfig {
	@Bean
	public RestClient restClient() {
		return RestClient.create();
	}
}
