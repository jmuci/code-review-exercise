package com.tenmile.labs.codereview.network

import com.tenmile.labs.codereview.model.Task
import com.tenmile.labs.codereview.model.TaskCategory
import com.tenmile.labs.codereview.model.UserProfile
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.*

// Bad practices:
// - Mixing Call<T> and suspend functions (inconsistent API style)
// - No error wrapper/sealed result type
// - Hardcoded paths without constants
// - No timeout configuration shown
// - Some endpoints return raw Response, others return direct objects

interface TaskApiService {

    // Bad: Using Call<T> instead of suspend - inconsistent with other methods
    @GET("api/v1/tasks")
    fun getAllTasks(): Call<List<Task>>

    // OK-ish: suspend function
    @GET("api/v1/tasks/{id}")
    suspend fun getTaskById(@Path("id") taskId: Long): Response<Task>

    // Bad: No @Body annotation, passing too many params individually
    @POST("api/v1/tasks")
    suspend fun createTask(
        @Query("title") title: String,
        @Query("description") description: String,
        @Query("priority") priority: Int,
        @Query("status") status: String,
        @Query("assigneeId") assigneeId: String?,
        @Query("dueDate") dueDate: String?  // Bad: Date as raw string
    ): Response<Task>

    @PUT("api/v1/tasks/{id}")
    suspend fun updateTask(
        @Path("id") taskId: Long,
        @Body task: Task
    ): Response<Task>

    @DELETE("api/v1/tasks/{id}")
    suspend fun deleteTask(@Path("id") taskId: Long): Response<Void>

    // Bad: GET request with side effects (marking complete should be POST/PUT)
    @GET("api/v1/tasks/{id}/complete")
    suspend fun markTaskComplete(@Path("id") taskId: Long): Response<Task>

    @GET("api/v1/categories")
    fun getCategories(): Call<List<TaskCategory>>

    @GET("api/v1/users/{id}")
    suspend fun getUserProfile(@Path("id") userId: String): Response<UserProfile>

    // Bad: No pagination support
    @GET("api/v1/tasks/search")
    suspend fun searchTasks(@Query("q") query: String): Response<List<Task>>
}

// Bad: Singleton with hardcoded URL, no dependency injection friendly
// Also: No interceptors for auth, logging, etc.
object ApiClient {

    // Bad: Hardcoded base URL, no build variant support
    private const val BASE_URL = "https://api.taskmanager.com/"

    // Bad: Lazy initialization without thread safety concerns addressed
    // Bad: No OkHttpClient configuration (timeouts, interceptors)
    private val retrofit by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
            .build()
    }

    // Bad: Creating new service instance possibility if accessed from different contexts
    val taskService: TaskApiService by lazy {
        retrofit.create(TaskApiService::class.java)
    }

    // Bad: This function creates a new instance every time
    fun getService(): TaskApiService {
        return retrofit.create(TaskApiService::class.java)
    }
}