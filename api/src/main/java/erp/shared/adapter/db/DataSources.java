package erp.shared.adapter.db;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
class DataSources {

    /** The main pool, used by JPA and {@code @Transactional}. Its user can only read views. */
    @Bean
    @Primary
    @ConfigurationProperties("erp.datasource.read")
    HikariDataSource readDataSource() {
        return new HikariDataSource();
    }

    /** Its user can only execute procedures. */
    @Bean(defaultCandidate = false)
    @ConfigurationProperties("erp.datasource.write")
    HikariDataSource writeDataSource() {
        return new HikariDataSource();
    }

    /** Calls procedures. Joins the transaction opened by the write session. */
    @Bean(defaultCandidate = false)
    JdbcClient writeJdbc(@Qualifier("writeDataSource") HikariDataSource writeDataSource) {
        return JdbcClient.create(writeDataSource);
    }
}
