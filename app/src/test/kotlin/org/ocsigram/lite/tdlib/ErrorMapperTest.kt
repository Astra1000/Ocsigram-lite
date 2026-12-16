package org.ocsigram.lite.tdlib

import org.junit.Assert.assertEquals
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
}
