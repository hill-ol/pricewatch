package io.github.hillol.pricewatch;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Starts the whole app on Postgres, which also checks the Flyway schema matches the entities. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PricewatchApplicationTests {

	@Test
	void contextLoads() {
	}

}
