package com.lagersystem.interactivesystem.di

import android.content.Context
import com.lagersystem.interactivesystem.util.ConnectivityObserver
import com.lagersystem.interactivesystem.util.NetworkConnectivityObserver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val auth = original.header("Authorization")
                val request = if (auth != null) {
                    original.newBuilder().header("Authorization", auth).build()
                } else {
                    original
                }
                chain.proceed(request)
            }
            .build()
    }

    @Provides
    @Singleton
    fun provideConnectivityObserver(@ApplicationContext context: Context): ConnectivityObserver {
        return NetworkConnectivityObserver(context)
    }
}
