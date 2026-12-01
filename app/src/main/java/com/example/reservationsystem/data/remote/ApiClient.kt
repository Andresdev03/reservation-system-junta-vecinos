package com.example.reservationsystem.data.remote

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    // Nivel BASIC: no registra cabeceras ni cuerpos (no filtra contraseñas ni tokens).
    private fun logging() = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val clienteConToken: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val token = SessionStore.token
                val peticion = if (token != null) {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    chain.request()
                }

                val respuesta = chain.proceed(peticion)
                if (respuesta.code == 401 && token != null) {
                    SessionStore.expirar()
                }
                respuesta
            })
            .addInterceptor(logging())
            .build()
    }

    // Sin token: las APIs de terceros no deben recibir tus credenciales.
    private val clienteExterno: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor(logging())
            .build()
    }

    private fun retrofit(baseUrl: String, cliente: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    val authApi: AuthApi by lazy {
        retrofit(ApiConfig.ADMIN_URL, clienteConToken).create(AuthApi::class.java)
    }

    val feriadosApi: FeriadosApi by lazy {
        retrofit(ApiConfig.FERIADOS_URL, clienteExterno).create(FeriadosApi::class.java)
    }

    // En el bloque 2 se agregan reservasApi y finanzasApi con clienteConToken.
    val reservasApi: ReservasApi by lazy {
        retrofit(ApiConfig.RESERVAS_URL, clienteConToken).create(ReservasApi::class.java)
    }

    // finanzasApi se agrega en el bloque 3.
    val finanzasApi: FinanzasApi by lazy {
        retrofit(ApiConfig.FINANZAS_URL, clienteConToken).create(FinanzasApi::class.java)
    }
}