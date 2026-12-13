package com.soms.config;

import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;

/**
 * Jackson 全局配置（架构 §1：时间字段统一 yyyy-MM-dd HH:mm:ss 字符串）
 *
 * <p>LocalDateTime 序列化/反序列化与 java.util.Date 均按该格式；时区 Asia/Shanghai。</p>
 *
 * @author dev-1
 */
@Configuration
public class JacksonConfig {

    /** 全局时间格式 */
    public static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
        return builder -> builder
                .serializers(new LocalDateTimeSerializer(formatter))
                .deserializers(new LocalDateTimeDeserializer(formatter))
                .simpleDateFormat(DATE_TIME_PATTERN)
                .timeZone(TimeZone.getTimeZone("Asia/Shanghai"));
    }
}