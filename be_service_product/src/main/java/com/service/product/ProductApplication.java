package com.service.product;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class ProductApplication {

	public static void main(String[] args) {
		SpringApplication.run(ProductApplication.class, args);
	}

	// Chuyển đổi cột pro_img / cate_img cũ sang BIGINT (ID ảnh) và dọn dữ liệu tên file cũ
	@Bean
	public CommandLineRunner migrateImageIdColumns(JdbcTemplate jdbcTemplate) {
		return args -> {
			try {
				jdbcTemplate.execute("UPDATE tb_product SET pro_img = NULL WHERE pro_img IS NOT NULL AND CAST(pro_img AS CHAR) NOT REGEXP '^[0-9]+$'");
				jdbcTemplate.execute("ALTER TABLE tb_product MODIFY COLUMN pro_img BIGINT NULL");
			} catch (Exception ignored) {
			}
			try {
				jdbcTemplate.execute("UPDATE tb_category SET cate_img = NULL WHERE cate_img IS NOT NULL AND CAST(cate_img AS CHAR) NOT REGEXP '^[0-9]+$'");
				jdbcTemplate.execute("ALTER TABLE tb_category MODIFY COLUMN cate_img BIGINT NULL");
			} catch (Exception ignored) {
			}
		};
	}

}
