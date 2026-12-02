package com.baljaguk.ybsy.global.security;

/** Supplies the authenticated account ID to user-owned domain services. */
public interface CurrentUserIdProvider {

    long getCurrentUserId();

    /** Resolve and lock the account row until the caller's transaction completes. */
    long getCurrentUserIdForUpdate();
}
