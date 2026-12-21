package com.capital;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	OracleContainer oracleFreeContainer() {
		return new OracleContainer(DockerImageName.parse("gvenzl/oracle-free:slim-faststart"));
	}

	/** 로컬 .env나 환경변수의 DEMO_PASSWORD와 관계없이 테스트는 기본 비밀번호로 직원 로그인을 한다. */
	@Bean
	DynamicPropertyRegistrar demoPassword() {
		return registry -> registry.add("DEMO_PASSWORD", () -> "capital1!");
	}

}
