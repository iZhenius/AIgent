package com.izhenius.aigent.di

import android.app.Application
import androidx.room.Room
import com.izhenius.aigent.data.database.ChatDatabase
import com.izhenius.aigent.data.network.HFApi
import com.izhenius.aigent.data.network.OpenAiApi
import com.izhenius.aigent.data.repository.ChatRepositoryImpl
import com.izhenius.aigent.data.repository.HFRepositoryImpl
import com.izhenius.aigent.data.repository.OpenAiRepositoryImpl
import com.izhenius.aigent.domain.repository.ChatRepository
import com.izhenius.aigent.domain.repository.HFRepository
import com.izhenius.aigent.domain.repository.OpenAiRepository
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

object ServiceLocator {

    private var application: Application? = null

    fun init(application: Application) {
        this.application = application
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val openAiApi: OpenAiApi by lazy {
        OpenAiApi(okHttpClient)
    }

    private val hfApi: HFApi by lazy {
        HFApi(okHttpClient)
    }

    private val chatDatabase: ChatDatabase by lazy {
        val app = application ?: throw IllegalStateException("ServiceLocator not initialized. Call init() first.")
        Room.databaseBuilder(
            app,
            ChatDatabase::class.java,
            "chat_database"
        ).build()
    }

    val openAiRepository: OpenAiRepository by lazy {
        OpenAiRepositoryImpl(openAiApi)
    }

    val hfRepository: HFRepository by lazy {
        HFRepositoryImpl(hfApi)
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepositoryImpl(chatDatabase.chatDao())
    }
}

