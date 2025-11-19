package com.izhenius.aigent.di

import android.app.Application
import androidx.room.Room
import com.izhenius.aigent.data.database.ChatDatabase
import com.izhenius.aigent.data.network.HFApi
import com.izhenius.aigent.data.network.McpHttpClient
import com.izhenius.aigent.data.network.OpenAiApi
import com.izhenius.aigent.data.repository.ChatRepositoryImpl
import com.izhenius.aigent.data.repository.HFRepositoryImpl
import com.izhenius.aigent.data.repository.OpenAiRepositoryImpl
import com.izhenius.aigent.domain.repository.ChatRepository
import com.izhenius.aigent.domain.repository.HFRepository
import com.izhenius.aigent.domain.repository.OpenAiRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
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

    private val httpClient: HttpClient by lazy {
        HttpClient(CIO) {
            // Configure timeouts for MCP server calls
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000 // 30 seconds
                requestTimeoutMillis = 300_000 // 5 minutes (for long-running MCP operations)
                socketTimeoutMillis = 300_000 // 5 minutes
            }
            
            // MCP uses JSON-RPC, so we don't need ContentNegotiation
            // The MCP SDK handles JSON-RPC serialization internally
        }
    }

    private val openAiApi: OpenAiApi by lazy {
        OpenAiApi(okHttpClient)
    }

    private val hfApi: HFApi by lazy {
        HFApi(okHttpClient)
    }

    private val mcpHttpClient: McpHttpClient by lazy {
        McpHttpClient(
            httpClient = httpClient,
            // IMPORTANT: For Android Emulator, use "http://10.0.2.2:8080/mcp" instead of localhost
            // For physical device, use your computer's IP address (e.g., "http://192.168.1.100:8080/mcp")
            baseUrl = "http://10.0.2.2:8080/mcp",
        )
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
        OpenAiRepositoryImpl(openAiApi, mcpHttpClient)
    }

    val hfRepository: HFRepository by lazy {
        HFRepositoryImpl(hfApi)
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepositoryImpl(chatDatabase.chatDao())
    }
}
