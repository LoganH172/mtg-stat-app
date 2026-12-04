package com.example.mtgstatapp.client

import android.content.Context
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient


/*Since the server should be stateless, it shouldn't handle image requests and that should be on the client.
Likewise, since Scryfall blocks image requests without a User-Agent or Accept header, the client must build one
to use to pull images from Scryfall. This is a separate file from the gRPC client to demonstrate that
there are separate entities and do not interfere with one another. Returns an ImageLoader instance to use
 when calling AsyncImage composable*/

class ScryfallHeader(private val context: Context){

    fun ScryfallImageHeader() : ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "CommanderLedger/1.0")
                    .header("Accept", "*/*")
                    .build()
                chain.proceed(request)
            }
            .build()

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .build()
    }
}
