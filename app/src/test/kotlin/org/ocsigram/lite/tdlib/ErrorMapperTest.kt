package org.ocsigram.lite.tdlib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.ocsigram.lite.common.AppError

class ErrorMapperTest {
    @Test
    fun mapsUnauthorized() {
        assertEquals(
            AppError.Unauthorized,
            ErrorMapper.fromTdError(401, "UNAUTHORIZED"),
        )
    }

    @Test
    fun mapsFloodWait() {
        assertEquals(
            AppError.FloodWait(42),
            ErrorMapper.fromTdError(420, "FLOOD_WAIT_42"),
        )
    }

    @Test
    fun mapsExpiredCode() {
        assertEquals(
            AppError.CodeExpired,
            ErrorMapper.fromTdError(400, "PHONE_CODE_EXPIRED"),
        )
    }

    @Test
    fun mapsServerError() {
        assertEquals(
            AppError.Server(503),
            ErrorMapper.fromTdError(503, "Service unavailable"),
        )
    }

    @Test
    fun mapsRetryAfterFromTooManyRequests() {
        assertEquals(
            AppError.FloodWait(17),
            ErrorMapper.fromTdError(429, "Too Many Requests: retry after 17"),
        )
    }

    @Test
    fun mapsTooManyRequestsWithoutRetryAfter() {
        assertEquals(
            AppError.TooManyRequests,
            ErrorMapper.fromTdError(429, "Too Many Requests"),
        )
    }

    @Test
    fun mapsPhoneNumberInvalid() {
        assertEquals(
            AppError.InvalidPhoneNumber,
            ErrorMapper.fromTdError(400, "PHONE_NUMBER_INVALID"),
        )
    }

    @Test
    fun mapsPasswordInvalid() {
        assertEquals(
            AppError.InvalidPassword,
            ErrorMapper.fromTdError(400, "PASSWORD_HASH_INVALID"),
        )
    }

    @Test
    fun mapsPhoneCodeInvalid() {
        assertEquals(
            AppError.InvalidCode,
            ErrorMapper.fromTdError(400, "PHONE_CODE_INVALID"),
        )
    }

    @Test
    fun unknownIncludesTdLibDetails() {
        val error = ErrorMapper.fromTdError(400, "SOME_NEW_ERROR")
        assertTrue(error is AppError.Unknown)
        error as AppError.Unknown
        assertEquals(400, error.code)
        assertEquals("SOME_NEW_ERROR", error.message)
    }
}
