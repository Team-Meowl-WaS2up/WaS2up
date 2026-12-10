package com.meowl.was2up.common.di

import com.meowl.was2up.BuildConfig
import com.meowl.was2up.appointment.data.AppointmentApi
import com.meowl.was2up.auth.data.AuthApi
import com.meowl.was2up.auth.data.KakaoLoginClient
import com.meowl.was2up.auth.data.KakaoSdkLoginClient
import com.meowl.was2up.auth.data.SharedPrefsTokenStore
import com.meowl.was2up.auth.data.TokenStore
import com.meowl.was2up.common.network.ApiJson
import com.meowl.was2up.common.network.AuthInterceptor
import com.meowl.was2up.common.session.SessionManager
import com.meowl.was2up.recommendation.PlaceLookupClient
import com.meowl.was2up.recommendation.PlaceSearchClient
import com.meowl.was2up.recommendation.Recommender
import com.meowl.was2up.recommendation.data.RemoteRecommendationGateway
import com.meowl.was2up.recommendation.domain.RecommendationGateway
import com.meowl.was2up.recommendation.kakao.AddressSearchClient
import com.meowl.was2up.recommendation.kakao.KakaoLocalClient
import com.meowl.was2up.user.data.UserApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds abstract fun tokenStore(impl: SharedPrefsTokenStore): TokenStore

    @Binds abstract fun kakaoLoginClient(impl: KakaoSdkLoginClient): KakaoLoginClient

    @Binds abstract fun recommendationGateway(impl: RemoteRecommendationGateway): RecommendationGateway
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun okHttpClient(tokens: TokenStore, session: Provider<SessionManager>): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokens) { session.get().onUnauthorized() })
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun retrofit(client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            // Retrofit은 baseUrl이 /로 끝나야 한다.
            .baseUrl(BuildConfig.SERVER_BASE_URL.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides @Singleton fun authApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)

    @Provides @Singleton fun userApi(retrofit: Retrofit): UserApi = retrofit.create(UserApi::class.java)

    @Provides @Singleton fun appointmentApi(retrofit: Retrofit): AppointmentApi = retrofit.create(AppointmentApi::class.java)

    /** 카카오 Local API는 앱이 직접 부른다(SRS 3장, 10장 3번). REST 키는 local.properties에서 BuildConfig로 들어온다. */
    @Provides
    @Singleton
    fun kakaoLocalClient(): KakaoLocalClient = KakaoLocalClient(BuildConfig.KAKAO_REST_API_KEY)

    @Provides fun placeLookupClient(client: KakaoLocalClient): PlaceLookupClient = client

    @Provides fun placeSearchClient(client: KakaoLocalClient): PlaceSearchClient = client

    @Provides fun addressSearchClient(client: KakaoLocalClient): AddressSearchClient = client

    @Provides @Singleton fun recommender(places: PlaceSearchClient): Recommender = Recommender(places)
}
