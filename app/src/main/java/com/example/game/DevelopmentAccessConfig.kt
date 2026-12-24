package com.example.game

import com.example.BuildConfig

/**
 * TEMPORARY DEBUG-ONLY LOCAL DEVELOPMENT SANDBOX CONFIGURATION.
 *
 * This is the SINGLE switch controlling whether debug builds launch into the
 * in-memory Local Development Sandbox without Google Sign-In or Firebase.
 *
 * Behavior matrix:
 * - Debug build + [ENABLED] == `true`: Local Development Sandbox is active.
 * - Debug build + [ENABLED] == `false`: Normal mandatory Google Sign-In flow.
 * - Release build (`BuildConfig.DEBUG == false`): Normal mandatory Google Sign-In
 *   is ALWAYS enforced regardless of [ENABLED].
 *
 * To restore normal authentication in debug builds later, set [ENABLED] to `false`.
 */
object DevelopmentAccessConfig {
    /** Single centralized switch for the temporary Local Development Sandbox. */
    const val ENABLED: Boolean = true

    /** Internal session identifier for in-memory sandbox state. Never a Firebase UID. */
    const val SANDBOX_USER_ID: String = "local_dev_sandbox"

    /**
     * Returns `true` ONLY when running a debug build with [ENABLED] set to `true`.
     * Release builds can never bypass authentication through this config.
     */
    fun isSandboxActive(
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        enabled: Boolean = ENABLED
    ): Boolean = isDebugBuild && enabled
}
