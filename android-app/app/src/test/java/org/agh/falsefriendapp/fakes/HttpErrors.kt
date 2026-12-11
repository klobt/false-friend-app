package org.agh.falsefriendapp.fakes

import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

fun httpError(code: Int): HttpException {
    return HttpException(Response.error<Any>(code, "".toResponseBody()))
}
