package com.baljaguk.ybsy.global.security;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CurrentUserIdFallbackConfiguration {

    @Bean
    @ConditionalOnMissingBean(CurrentUserIdProvider.class)
    CurrentUserIdProvider unavailableCurrentUserIdProvider() {
        // TODO: Resolve the user ID from the authenticated principal and lock the account row for writes.
        return new CurrentUserIdProvider() {
            @Override
            public long getCurrentUserId() {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }

            @Override
            public long getCurrentUserIdForUpdate() {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
        };
    }
}
