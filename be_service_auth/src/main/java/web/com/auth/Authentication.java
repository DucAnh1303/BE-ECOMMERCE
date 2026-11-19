package web.com.auth;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootApplication
public class Authentication {

    public static void main(String[] args) {
        SpringApplication.run(Authentication.class, args);
    }

    @Bean
    public CommandLineRunner migrateRoleCheckConstraint(JdbcTemplate jdbcTemplate) {
        return args -> {
            try {
                jdbcTemplate.execute("ALTER TABLE tb_role DROP CONSTRAINT IF EXISTS tb_role_role_check");
            } catch (Exception ignored) {
            }
        };
    }

}
