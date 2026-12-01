package cn.faculty;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FacultyApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(FacultyApplication.class, args);
        if (context.getEnvironment().getProperty("faculty.course-data", Boolean.class, false)) context.close();
    }

    @Bean
    Clock businessClock() {
        return Clock.system(ZoneId.of("Asia/Shanghai"));
    }
}

