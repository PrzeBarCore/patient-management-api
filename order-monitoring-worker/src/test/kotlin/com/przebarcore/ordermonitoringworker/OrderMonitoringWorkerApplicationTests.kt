package com.przebarcore.ordermonitoringworker

import com.przebarcore.ordermonitoringworker.outbox.sender.EventSender
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class OrderMonitoringWorkerApplicationTests {

	@MockitoBean
	private lateinit var eventSender: EventSender

	companion object {

		@Container
		@ServiceConnection
		@JvmStatic
		val postgres = PostgreSQLContainer(
			DockerImageName.parse("postgres:16")
		)
	}

	@Test
	fun contextLoads() {
	}

}
