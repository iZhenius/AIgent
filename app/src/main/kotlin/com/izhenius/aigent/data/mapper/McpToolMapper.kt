package com.izhenius.aigent.data.mapper

import android.util.Log
import io.modelcontextprotocol.kotlin.sdk.ListToolsResult
import org.json.JSONArray
import org.json.JSONObject

/**
 * Converts MCP SDK tools to OpenAI tool format.
 * OpenAI tools use the function calling format with type "function".
 */
fun ListToolsResult.toOpenAiToolsFormat(): JSONArray {
    val toolsArray = JSONArray()

    try {
        this.tools.forEach { mcpTool ->
            try {
                val toolObject = JSONObject()
                toolObject.put("type", "function")

                val functionObject = JSONObject()
                functionObject.put("name", mcpTool.name ?: "")
                functionObject.put("description", mcpTool.description ?: "")

                // Convert MCP input schema to OpenAI function parameters
                // Safely access the inputSchema without triggering lazy evaluation
                val parametersObject = try {
                    val inputSchema = mcpTool.inputSchema
                    // The inputSchema should be a JSON schema object
                    // Access it safely to avoid triggering any network calls
                    when {
                        inputSchema is Map<*, *> -> {
                            @Suppress("UNCHECKED_CAST")
                            convertJsonSchemaToJsonObject(inputSchema as Map<String, Any?>)
                        }
                        else -> {
                            // If we can't determine the structure, create a minimal valid schema
                            Log.w("McpToolMapper", "Unknown inputSchema type for tool ${mcpTool.name}, using default schema")
                            JSONObject().apply {
                                put("type", "object")
                                put("properties", JSONObject())
                                put("required", JSONArray())
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("McpToolMapper", "Error converting inputSchema for tool ${mcpTool.name}: ${e.message}", e)
                    // Return a minimal valid schema on error
                    JSONObject().apply {
                        put("type", "object")
                        put("properties", JSONObject())
                        put("required", JSONArray())
                    }
                }

                functionObject.put("parameters", parametersObject)
                toolObject.put("function", functionObject)
                toolsArray.put(toolObject)
            } catch (e: Exception) {
                Log.e("McpToolMapper", "Error processing tool ${mcpTool.name}: ${e.message}", e)
                // Continue with next tool instead of failing completely
            }
        }
    } catch (e: Exception) {
        Log.e("McpToolMapper", "Error converting tools to OpenAI format: ${e.message}", e)
        // Return empty array on error rather than crashing
    }

    return toolsArray
}

/**
 * Recursively converts a JSON schema (Map<String, Any?>) to JSONObject
 */
private fun convertJsonSchemaToJsonObject(schema: Map<String, Any?>): JSONObject {
    val jsonObject = JSONObject()
    
    try {
        schema.forEach { (key, value) ->
            when (value) {
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    jsonObject.put(key, convertJsonSchemaToJsonObject(value as Map<String, Any?>))
                }
                is List<*> -> {
                    val array = JSONArray()
                    value.forEach { item ->
                        when (item) {
                            is Map<*, *> -> {
                                @Suppress("UNCHECKED_CAST")
                                array.put(convertJsonSchemaToJsonObject(item as Map<String, Any?>))
                            }
                            else -> array.put(item)
                        }
                    }
                    jsonObject.put(key, array)
                }
                null -> jsonObject.put(key, JSONObject.NULL)
                else -> jsonObject.put(key, value)
            }
        }
    } catch (e: Exception) {
        Log.w("McpToolMapper", "Error converting schema: ${e.message}", e)
    }
    
    return jsonObject
}
