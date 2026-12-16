package com.example.demo.db;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据库连接自检接口。
 * <p>
 * GET /api/db/ping 会真实向 MySQL 发一条查询，能返回就说明连接池、账号、库名都通了。
 */
@RestController
@RequestMapping("/api/db")
public class DbPingController {

	private final JdbcTemplate jdbcTemplate;

	public DbPingController(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@GetMapping("/ping")
	public Map<String, Object> ping() {
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("connected", true);
		result.put("version", jdbcTemplate.queryForObject("SELECT VERSION()", String.class));
		result.put("database", jdbcTemplate.queryForObject("SELECT DATABASE()", String.class));
		result.put("serverTime", jdbcTemplate.queryForObject("SELECT NOW()", String.class));
		return result;
	}

}