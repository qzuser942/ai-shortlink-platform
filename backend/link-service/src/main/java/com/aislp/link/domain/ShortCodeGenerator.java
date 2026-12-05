package com.aislp.link.domain;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 短码生成与校验（SRS 7.2.1）：自动 7 位 Base62、自定义 4–16 位、保留字禁用。
 */
@Component
public class ShortCodeGenerator {

    private static final String BASE62 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final Pattern CUSTOM_PATTERN = Pattern.compile("^[A-Za-z0-9]{4,16}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final int autoLength;
    private final Set<String> reservedWords;

    public ShortCodeGenerator(@Value("${app.shortcode.auto-length:7}") int autoLength,
                              @Value("${app.shortcode.reserved-words:api,admin,internal,health,actuator}") String reserved) {
        this.autoLength = autoLength;
        this.reservedWords = Arrays.stream(reserved.split(","))
                .map(String::trim).map(String::toLowerCase).collect(Collectors.toSet());
    }

    public String generate() {
        StringBuilder builder = new StringBuilder(autoLength);
        for (int i = 0; i < autoLength; i++) {
            builder.append(BASE62.charAt(RANDOM.nextInt(BASE62.length())));
        }
        return builder.toString();
    }

    public String validateCustom(String code) {
        String value = code.trim();
        if (!CUSTOM_PATTERN.matcher(value).matches()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "自定义短码须为 4–16 位字母或数字");
        }
        if (reservedWords.contains(value.toLowerCase())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "该短码为保留字");
        }
        return value;
    }
}
