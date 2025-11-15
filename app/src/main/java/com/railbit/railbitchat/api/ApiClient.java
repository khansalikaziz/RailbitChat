package com.railbit.railbitchat.api;

import android.content.Context;
//import com.railbit.railbitchat.BuildConfig;  // Ensure this is available (default in Android projects)
import com.railbit.railbitchat.utils.Constants;
import com.railbit.railbitchat.utils.SharedPrefsManager;
import okhttp3.ConnectionPool;
import okhttp3.Dns;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class ApiClient {

    private static Retrofit retrofit = null;
    private static ApiService apiService = null;
    private static final ConnectionPool connectionPool =
            new ConnectionPool(5, 5, TimeUnit.MINUTES);  // Reuse 5 connections for chat frequency

    public static ApiService getApiService(Context context) {
        if (apiService == null) {
            // Use app context to avoid Activity leaks
            Context appContext = context.getApplicationContext();
            retrofit = getRetrofitInstance(appContext);
            apiService = retrofit.create(ApiService.class);
        }
        return apiService;
    }

    private static Retrofit getRetrofitInstance(Context context) {
        if (retrofit != null) return retrofit;

        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.NONE);

        OkHttpClient.Builder httpClient = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(10, 10, TimeUnit.MINUTES))
                .retryOnConnectionFailure(true)
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    Request.Builder requestBuilder = original.newBuilder();

                    String token = SharedPrefsManager.getInstance(context).getToken();
                    if (token != null && !token.isEmpty()) {
                        requestBuilder.header("Authorization", "Bearer " + token);
                    }

                    return chain.proceed(requestBuilder.build());
                });

        retrofit = new Retrofit.Builder()
                .baseUrl(Constants.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(httpClient.build())
                .build();

        return retrofit;
    }


    public static void resetApiClient() {
        retrofit = null;
        apiService = null;
    }
}
