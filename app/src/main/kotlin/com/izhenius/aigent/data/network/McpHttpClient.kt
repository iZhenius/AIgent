package com.izhenius.aigent.data.network

import android.util.Log
import io.ktor.client.HttpClient
import io.modelcontextprotocol.kotlin.sdk.Implementation
import io.modelcontextprotocol.kotlin.sdk.ListToolsResult
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.client.StreamableHttpClientTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class McpHttpClient(
    private val baseUrl: String,
    private val httpClient: HttpClient,
) {
    private var client: Client? = null
    private var transport: StreamableHttpClientTransport? = null
    private val connectionMutex = Mutex()
    private var isConnected = false

    suspend fun connect() = withContext(Dispatchers.IO) {
        connectionMutex.withLock {
            if (isConnected && client != null) {
                Log.d("McpClient", "Already connected to MCP server")
                return@withContext
            }
            
            // Clean up any existing connection
            try {
                client?.close()
            } catch (e: Exception) {
                Log.w("McpClient", "Error closing existing client: ${e.message}")
            }
            client = null
            transport = null
            isConnected = false
            
            try {
                Log.d("McpClient", "Connecting to MCP server at: $baseUrl")
                Log.d("McpClient", "HttpClient engine: ${httpClient.engine::class.simpleName}")
                
                val mcpClient = Client(
                    clientInfo = Implementation(
                        name = "aigent-client",
                        version = "1.0.0"
                    )
                )
                
                Log.d("McpClient", "Creating StreamableHttpClientTransport with URL: $baseUrl")
                val mcpTransport = StreamableHttpClientTransport(
                    client = httpClient,
                    url = baseUrl,
                )
                
                Log.d("McpClient", "Calling mcpClient.connect()...")
                mcpClient.connect(mcpTransport)
                
                client = mcpClient
                transport = mcpTransport
                isConnected = true
                Log.d("McpClient", "Successfully connected to MCP server")
            } catch (e: Exception) {
                val errorMsg = "Failed to connect to MCP server at $baseUrl: ${e.message}"
                Log.e("McpClient", errorMsg, e)
                Log.e("McpClient", "Exception type: ${e::class.simpleName}")
                Log.e("McpClient", "Exception cause: ${e.cause?.message}")
                
                // Provide specific guidance for JSON-RPC errors
                if (e.message?.contains("Field 'id' is required") == true || 
                    e.message?.contains("JSONRPCResponse") == true) {
                    val detailedError = """
                        |JSON-RPC deserialization error detected. This usually means:
                        |1. The server at $baseUrl is not a valid MCP server
                        |2. The server is returning a non-JSON-RPC response (e.g., HTML error page, plain text, or different JSON format)
                        |3. The endpoint URL might be incorrect
                        |
                        |Please verify:
                        |- The MCP server is running and accessible
                        |- The URL endpoint is correct (should be the MCP server endpoint, not a general HTTP endpoint)
                        |- The server is configured to handle MCP JSON-RPC requests
                    """.trimMargin()
                    Log.e("McpClient", detailedError)
                }
                
                isConnected = false
                client = null
                transport = null
                throw e
            }
        }
    }

    suspend fun listTools(): ListToolsResult = withContext(Dispatchers.IO) {
        // Check if we need to connect first (outside the lock to avoid deadlock)
        val needsConnection = connectionMutex.withLock {
            client == null || !isConnected
        }
        
        if (needsConnection) {
            Log.d("McpClient", "Not connected, attempting to connect...")
            // Connect outside the lock
            connect()
        }
        
        // Now list tools with the lock
        connectionMutex.withLock {
            val currentClient = client ?: throw IllegalStateException("MCP client is null after connection attempt")
            try {
                Log.d("McpClient", "Listing MCP tools...")
                val result = currentClient.listTools()
                Log.d("McpClient", "Successfully retrieved ${result.tools.size} tools from MCP server")
                return@withContext result
            } catch (e: Exception) {
                val errorMsg = "Failed to list MCP tools: ${e.message}"
                Log.e("McpClient", errorMsg, e)
                Log.e("McpClient", "Exception type: ${e::class.simpleName}")
                Log.e("McpClient", "Exception cause: ${e.cause?.message}")
                Log.e("McpClient", "Stack trace: ${e.stackTrace.take(5).joinToString("\n")}")
                
                // Check if this is a JSON-RPC parsing error
                if (e.message?.contains("JSONRPCResponse") == true || 
                    e.message?.contains("Field 'id' is required") == true) {
                    Log.e("McpClient", "JSON-RPC parsing error detected. The MCP server may not be returning proper JSON-RPC responses.")
                    Log.e("McpClient", "This usually means the server response format is incorrect or the server is not MCP-compliant.")
                }
                
                // Mark as disconnected on error
                isConnected = false
                throw e
            }
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        connectionMutex.withLock {
            try {
                Log.d("McpClient", "Disconnecting from MCP server...")
                client?.close()
                Log.d("McpClient", "Disconnected from MCP server")
            } catch (e: Exception) {
                Log.w("McpClient", "Error disconnecting MCP client: ${e.message}", e)
            } finally {
                client = null
                transport = null
                isConnected = false
            }
        }
    }
}
