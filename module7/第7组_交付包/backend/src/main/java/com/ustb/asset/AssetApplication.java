package com.ustb.asset;

import edu.campus.authclient.CampusAuthConfiguration;
import org.springframework.context.annotation.Import;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 固定资产管理系统 启动类
 *
 * @author 第7组
 */
@SpringBootApplication
@Import(CampusAuthConfiguration.class)
@MapperScan("com.ustb.asset.**.mapper")
public class AssetApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssetApplication.class, args);
        System.out.println("""

                ============================================
                  固定资产管理系统 后端已启动
                  接口地址: http://localhost:8080/api
                ============================================
                """);
    }
}
