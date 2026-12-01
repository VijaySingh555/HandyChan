package net.rathour.handychan.data

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object Http {
    private const val USER_AGENT = "HandyChan/0.1 (Android; personal reader)"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build()
                )
            }
            .build()
    }
}
