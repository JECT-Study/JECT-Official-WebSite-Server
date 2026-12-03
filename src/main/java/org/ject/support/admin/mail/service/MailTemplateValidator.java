package org.ject.support.admin.mail.service;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.ject.support.admin.mail.domain.ReservedMailVariable;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.springframework.stereotype.Component;

@Component
public class MailTemplateValidator {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");
    private static final Pattern PLACEHOLDER_KEY_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    /**
     * ${KEY} 형태의 기본 문법이 올바른지 검증합니다.
     */
    public void validateSyntax(String template) {
        if (template == null) {
            throw new MailException(MailErrorCode.INVALID_TEMPLATE_SYNTAX);
        }

        int startIndex = 0;
        while (true) {
            int open = template.indexOf("${", startIndex);
            if (open < 0) {
                return;
            }

            int close = template.indexOf('}', open + 2);
            if (close < 0) {
                throw new MailException(MailErrorCode.INVALID_TEMPLATE_SYNTAX);
            }

            String key = template.substring(open + 2, close);
            if (!PLACEHOLDER_KEY_PATTERN.matcher(key).matches()) {
                throw new MailException(MailErrorCode.INVALID_TEMPLATE_SYNTAX);
            }

            startIndex = close + 1;
        }
    }

    /**
     * 템플릿에 시스템 변수만 사용되었는지 검증
     */
    public void validateAllowedPlaceholders(String template) {
        if (template == null) {
            throw new MailException(MailErrorCode.INVALID_TEMPLATE_SYNTAX);
        }

        Set<String> allowedKeys = getReservedVariableKeys();

        Set<String> usedKeys = extractPlaceholderKeys(template);
        Set<String> invalidKeys = usedKeys.stream()
                .filter(key -> !allowedKeys.contains(key))
                .collect(Collectors.toSet());

        if (!invalidKeys.isEmpty()) {
            throwUnsupportedVariable(invalidKeys);
        }
    }

    private void throwUnsupportedVariable(Set<String> invalidKeys) {
        String message = String.format("%s : [%s]",
                MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE.getMessage(),
                invalidKeys.stream()
                        .map(key -> key == null ? "null" : key)
                        .sorted()
                        .collect(Collectors.joining(", ")));
        throw new MailException(MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE, message);
    }

    private Set<String> getReservedVariableKeys() {
        Set<String> reservedKeys = new HashSet<>();
        for (ReservedMailVariable variable : ReservedMailVariable.values()) {
            reservedKeys.add(variable.name());
        }
        return reservedKeys;
    }

    private Set<String> extractPlaceholderKeys(String template) {
        Set<String> keys = new HashSet<>();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        while (matcher.find()) {
            keys.add(matcher.group(1));
        }
        return keys;
    }

    /**
     * 렌더링 결과에 치환되지 않은 placeholder가 없는지 검증합니다.
     */
    public void validateResolvedTemplate(String template, Long applyId) {
        validateSyntax(template);
        Set<String> unresolvedKeys = extractPlaceholderKeys(template);
        if (unresolvedKeys.isEmpty()) {
            return;
        }

        String message = String.format("%s (applyId=%s, keys=[%s])",
                MailErrorCode.UNRESOLVED_TEMPLATE_VARIABLE.getMessage(),
                applyId,
                unresolvedKeys.stream().sorted().collect(Collectors.joining(", ")));
        throw new MailException(MailErrorCode.UNRESOLVED_TEMPLATE_VARIABLE, message);
    }
}
