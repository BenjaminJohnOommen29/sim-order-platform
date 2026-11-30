package com.telecom.sim_order_platform;

import com.telecom.sim_order_platform.config.TestcontainerConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainerConfiguration.class)
//@TestConfiguration vech Component scan chyila. So import chyanam
class SimOrderPlatformApplicationTests {

	@Test
	void contextLoads() {

	}

}
