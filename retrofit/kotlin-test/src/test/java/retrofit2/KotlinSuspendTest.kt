/*
 * Copyright (C) 2018 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package retrofit2

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.net.UnknownHostException
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AFTER_REQUEST
import okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE
import okio.Timeout
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import retrofit2.helpers.ToStringConverterFactory
import retrofit2.http.GET
import retrofit2.http.HEAD
import retrofit2.http.Path

class KotlinSuspendTest {
  @get:Rule val server = MockWebServer()

  interface Service {
    @GET("/") suspend fun body(): String

    @GET("/") suspend fun bodyNullable(): String?

    @GET("/") suspend fun response(): Response<String>

    @GET("/") suspend fun unit()

    @HEAD("/") suspend fun headUnit()

    @GET("/{a}/{b}/{c}")
    suspend fun params(@Path("a") a: String, @Path("b") b: String, @Path("c") c: String): String

    @GET("/") suspend fun bodyWithCallType(): Call<String>

    @GET("/") suspend fun resultBody(): Result<String>

    @GET("/") suspend fun resultBodyNullable(): Result<String?>

    @GET("/") suspend fun resultUnit(): Result<Unit>
  }

  @Test
  fun body() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setBody("Hi"))

    val body = runBlocking { example.body() }
    assertThat(body).isEqualTo("Hi")
  }

  @Test
  fun body404() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setResponseCode(404))

    try {
      runBlocking { example.body() }
      fail()
    } catch (e: HttpException) {
      assertThat(e.code()).isEqualTo(404)
    }
  }

  @Test
  fun bodyFailure() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setSocketPolicy(DISCONNECT_AFTER_REQUEST))

    try {
      runBlocking { example.body() }
      fail()
    } catch (e: IOException) {}
  }

  @Test
  fun bodyThrowsOnNull() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setResponseCode(204))

    try {
      runBlocking { example.body() }
      fail()
    } catch (e: KotlinNullPointerException) {
      // Coroutines wraps exceptions with a synthetic trace so fall back to cause message.
      val message = e.message ?: (e.cause as KotlinNullPointerException).message
      assertThat(message)
        .isEqualTo(
          "Response from retrofit2.KotlinSuspendTest\$Service.body was null but response body type was declared as non-null"
        )
    }
  }

  @Ignore("Not working yet")
  @Test
  fun bodyNullable() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setResponseCode(204))

    val body = runBlocking { example.bodyNullable() }
    assertThat(body).isNull()
  }

  @Test
  fun response() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setBody("Hi"))

    val response = runBlocking { example.response() }
    assertThat(response.code()).isEqualTo(200)
    assertThat(response.body()).isEqualTo("Hi")
  }

  @Test
  fun response404() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setResponseCode(404))

    val response = runBlocking { example.response() }
    assertThat(response.code()).isEqualTo(404)
  }

  @Test
  fun responseFailure() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setSocketPolicy(DISCONNECT_AFTER_REQUEST))

    try {
      runBlocking { example.response() }
      fail()
    } catch (e: IOException) {}
  }

  @Test
  fun unit() {
    val retrofit = Retrofit.Builder().baseUrl(server.url("/")).build()
    val example = retrofit.create(Service::class.java)
    server.enqueue(MockResponse().setBody("Unit"))
    runBlocking { example.unit() }
  }

  @Test
  fun unitNullableBody() {
    val retrofit = Retrofit.Builder().baseUrl(server.url("/")).build()
    val example = retrofit.create(Service::class.java)
    server.enqueue(MockResponse().setResponseCode(204))
    runBlocking { example.unit() }
  }

  @Test
  fun headUnit() {
    val retrofit = Retrofit.Builder().baseUrl(server.url("/")).build()
    val example = retrofit.create(Service::class.java)
    server.enqueue(MockResponse())
    runBlocking { example.headUnit() }
  }

  @Test
  fun params() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse())

    runBlocking { example.params("1", "2", "3") }
    val request = server.takeRequest()
    assertThat(request.path).isEqualTo("/1/2/3")
  }

  @Test
  fun cancelationWorks() {
    lateinit var call: okhttp3.Call

    val okHttpClient = OkHttpClient()
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .callFactory {
          val newCall = okHttpClient.newCall(it)
          call = newCall
          newCall
        }
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    // This leaves the connection open indefinitely allowing us to cancel without racing a body.
    server.enqueue(MockResponse().setSocketPolicy(NO_RESPONSE))

    val deferred = GlobalScope.async { example.body() }

    // This will block until the server has received the request ensuring it's in flight.
    server.takeRequest()

    deferred.cancel()
    assertTrue(call.isCanceled())
  }

  @Test
  fun doesNotUseCallbackExecutor() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .callbackExecutor { fail() }
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setBody("Hi"))

    val body = runBlocking { example.body() }
    assertThat(body).isEqualTo("Hi")
  }

  @Test
  fun usesCallAdapterForCall() {
    val callAdapterFactory =
      object : CallAdapter.Factory() {
        override fun get(
          returnType: Type,
          annotations: Array<Annotation>,
          retrofit: Retrofit,
        ): CallAdapter<*, *>? {
          if (getRawType(returnType) != Call::class.java) {
            return null
          }
          if (getParameterUpperBound(0, returnType as ParameterizedType) != String::class.java) {
            return null
          }
          return object : CallAdapter<String, Call<String>> {
            override fun responseType() = String::class.java

            override fun adapt(call: Call<String>): Call<String> {
              return object : Call<String> by call {
                override fun enqueue(callback: Callback<String>) {
                  call.enqueue(
                    object : Callback<String> by callback {
                      override fun onResponse(call: Call<String>, response: Response<String>) {
                        if (response.isSuccessful) {
                          callback.onResponse(call, Response.success(response.body()?.repeat(5)))
                        } else {
                          callback.onResponse(call, response)
                        }
                      }
                    }
                  )
                }
              }
            }
          }
        }
      }

    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addCallAdapterFactory(callAdapterFactory)
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    server.enqueue(MockResponse().setBody("Hi"))

    val body = runBlocking { example.body() }
    assertThat(body).isEqualTo("HiHiHiHiHi")
  }

  @Test
  fun checkedExceptionsAreNotSynchronouslyThrownForBody() = runBlocking {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addCallAdapterFactory(
          SynchronousEnqueueReplyCallAdapterFactory(Result.failure(UnknownHostException()))
        )
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    // Run with a dispatcher that prevents yield from actually deferring work. An old workaround
    // for this problem relied on yield, but it is not guaranteed to prevent direct execution.
    withContext(DirectUnconfinedDispatcher) {
      try {
        example.body()
        fail()
      } catch (_: UnknownHostException) {
        // We expect IOException, the bad behavior will wrap this in UndeclaredThrowableException.
      }
    }
  }

  @Test
  fun checkedExceptionsAreNotSynchronouslyThrownForResponse() = runBlocking {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addCallAdapterFactory(
          SynchronousEnqueueReplyCallAdapterFactory(Result.failure(UnknownHostException()))
        )
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    // Run with a dispatcher that prevents yield from actually deferring work. An old workaround
    // for this problem relied on yield, but it is not guaranteed to prevent direct execution.
    withContext(DirectUnconfinedDispatcher) {
      try {
        example.response()
        fail()
      } catch (_: UnknownHostException) {
        // We expect IOException, the bad behavior will wrap this in UndeclaredThrowableException.
      }
    }
  }

  @Test
  fun bodyValueClassAlwaysDispatched(): Unit = runBlocking {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addCallAdapterFactory(ResultCallAdapterFactory)
        .addCallAdapterFactory(
          SynchronousEnqueueReplyCallAdapterFactory(Result.success(Response.success("Hi")))
        )
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    // Run with a dispatcher that prevents yield from actually deferring work. An old workaround
    // for this problem relied on yield, but it is not guaranteed to prevent direct execution.
    withContext(DirectUnconfinedDispatcher) {
      example.resultBody().onSuccess {
        // This function inlines the implicit type check assertion we want to test.
      }
    }
  }

  @Test
  fun bodyNullableValueClassAlwaysDispatched(): Unit = runBlocking {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addCallAdapterFactory(ResultCallAdapterFactory)
        .addCallAdapterFactory(
          SynchronousEnqueueReplyCallAdapterFactory(Result.success(Response.success("Hi")))
        )
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    // Run with a dispatcher that prevents yield from actually deferring work. An old workaround
    // for this problem relied on yield, but it is not guaranteed to prevent direct execution.
    withContext(DirectUnconfinedDispatcher) {
      example.resultBodyNullable().onSuccess {
        // This function inlines the implicit type check assertion we want to test.
      }
    }
  }

  @Test
  fun unitValueClassAlwaysDispatched(): Unit = runBlocking {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addCallAdapterFactory(ResultCallAdapterFactory)
        .addCallAdapterFactory(
          SynchronousEnqueueReplyCallAdapterFactory(Result.success(Response.success(Unit)))
        )
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    // Run with a dispatcher that prevents yield from actually deferring work. An old workaround
    // for this problem relied on yield, but it is not guaranteed to prevent direct execution.
    withContext(DirectUnconfinedDispatcher) {
      example.resultUnit().onSuccess {
        // This function inlines the implicit type check assertion we want to test.
      }
    }
  }

  @Test
  fun rejectCallReturnTypeWhenUsingSuspend() {
    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(ToStringConverterFactory())
        .build()
    val example = retrofit.create(Service::class.java)

    try {
      runBlocking { example.bodyWithCallType() }
      fail()
    } catch (e: IllegalArgumentException) {
      assertThat(e)
        .hasMessageThat()
        .isEqualTo(
          "Suspend functions should not return Call, as they already execute asynchronously.\n" +
            "Change its return type to class java.lang.String\n" +
            "    for method Service.bodyWithCallType"
        )
    }
  }

  @Suppress("EXPERIMENTAL_OVERRIDE")
  private object DirectUnconfinedDispatcher : CoroutineDispatcher() {
    override fun isDispatchNeeded(context: CoroutineContext): Boolean = false

    override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
  }

  private class SynchronousEnqueueReplyCallAdapterFactory(
    private val reply: Result<Response<Any>>
  ) : CallAdapter.Factory() {
    override fun get(
      returnType: Type,
      annotations: Array<out Annotation>,
      retrofit: Retrofit,
    ): CallAdapter<*, *>? {
      val returnClass = getRawType(returnType)
      if (returnClass != Call::class.java) {
        return null
      }
      val delegate = retrofit.nextCallAdapter(this, returnType, annotations)
      return SynchronousEnqueueFailureCallAdapter(delegate, reply)
    }

    private class SynchronousEnqueueFailureCallAdapter<T>(
      private val delegate: CallAdapter<*, *>,
      private val reply: Result<Response<T>>,
    ) : CallAdapter<T, Call<T>> {

      override fun responseType(): Type = delegate.responseType()

      override fun adapt(call: Call<T>): Call<T> {
        return SynchronousEnqueueFailureCall(call, reply)
      }

      private class SynchronousEnqueueFailureCall<T>(
        private val call: Call<T>,
        private val reply: Result<Response<T>>,
      ) : Call<T> by call {
        override fun enqueue(callback: Callback<T>) {
          reply
            .onSuccess {
              callback.onResponse(this, it)
            }
            .onFailure {
              callback.onFailure(this, it)
            }
        }

        override fun clone(): Call<T> = SynchronousEnqueueFailureCall(call.clone(), reply)
      }
    }
  }

  private object ResultCallAdapterFactory : CallAdapter.Factory() {
    override fun get(
      returnType: Type,
      annotations: Array<out Annotation?>,
      retrofit: Retrofit,
    ): CallAdapter<*, *>? {
      val returnClass = getRawType(returnType)
      if (returnClass != Call::class.java || returnType !is ParameterizedType) {
        return null
      }
      val callType = getParameterUpperBound(0, returnType)
      val callClass = getRawType(callType)
      if (callClass != Result::class.java || callType !is ParameterizedType) {
        return null
      }
      val resultType = getParameterUpperBound(0, callType)

      val callOfBody = Utils.ParameterizedTypeImpl(null, Call::class.java, resultType)
      val delegate = retrofit.callAdapter(callOfBody, annotations) as CallAdapter<Any, Call<Any>>
      return ResultBodyCallAdapter(delegate, resultType)
    }

    private class ResultBodyCallAdapter<T>(
      private val delegateAdapter: CallAdapter<T, Call<T>>,
      private val responseType: Type,
    ) : CallAdapter<T, Call<Result<T>>> {
      override fun responseType() = responseType

      override fun adapt(call: Call<T>): Call<Result<T>> {
        val delegatedCall = delegateAdapter.adapt(call)
        return ResultCall(delegatedCall)
      }

      private class ResultCall<T>(private val delegate: Call<T>) : Call<Result<T>> {
        override fun enqueue(callback: Callback<Result<T>>) {
          delegate.enqueue(
            object : Callback<T> {
              override fun onResponse(call: Call<T>, response: Response<T>) {
                callback.onResponse(
                  this@ResultCall,
                  Response.success(Result.success(response.body()!!)),
                )
              }

              override fun onFailure(call: Call<T>, t: Throwable) {
                callback.onResponse(this@ResultCall, Response.success(Result.failure(t)))
              }
            }
          )
        }

        override fun clone(): Call<Result<T>> = ResultCall(delegate)

        override fun cancel(): Unit = delegate.cancel()

        override fun isExecuted(): Boolean = delegate.isExecuted

        override fun isCanceled(): Boolean = delegate.isCanceled

        override fun request(): Request = delegate.request()

        override fun timeout(): Timeout = delegate.timeout()

        override fun execute(): Response<Result<T>> = TODO("Not implemented")
      }
    }
  }
}
