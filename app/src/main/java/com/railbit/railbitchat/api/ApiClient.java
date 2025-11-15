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
        if (retrofit != null) {
            return retrofit;
        }

        // Conditional logging: Headers in debug (fast), none in release
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
//        loggingInterceptor.setLevel(BuildConfig.DEBUG ?
//                HttpLoggingInterceptor.Level.HEADERS :  // Minimal overhead
//                HttpLoggingInterceptor.Level.NONE);     // No impact in release

        // Custom IPv4-only DNS to fix IPv6 resolution hangs
        Dns ipv4Dns = new Dns() {
            @Override
            public List<InetAddress> lookup(String hostname) throws UnknownHostException {
                if (hostname == null || hostname.isEmpty()) {
                    throw new UnknownHostException("hostname == null");
                }
                try {
                    // Get all addresses, filter IPv4 only (skips slow IPv6)
                    InetAddress[] addresses = InetAddress.getAllByName(hostname);
                    return Arrays.stream(addresses)
                            .filter(addr -> {
                                String addrStr = addr.getHostAddress();
                                return addrStr != null && !addrStr.contains(":");  // IPv4 only
                            })
                            .collect(Collectors.toList());
                } catch (UnknownHostException e) {
                    throw new UnknownHostException("Failed to resolve " + hostname + ": " + e.getMessage());
                }
            }
        };

        OkHttpClient.Builder httpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)  // Faster failure on bad networks
                .readTimeout(15, TimeUnit.SECONDS)     // Covers 43ms + mobile overhead
                .writeTimeout(15, TimeUnit.SECONDS)
                .connectionPool(connectionPool)        // Reuse connections
                .dns(ipv4Dns)                          // Key fix: IPv4 only
                .retryOnConnectionFailure(true)        // Retry transient issues
                .addInterceptor(loggingInterceptor)
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    Request.Builder requestBuilder = original.newBuilder();

                    // Add Authorization header
                    String token = SharedPrefsManager.getInstance(context).getToken();
                    if (token != null && !token.isEmpty()) {
                        requestBuilder.header("Authorization", "Bearer " + token);
                    }

                    Request request = requestBuilder.build();
                    return chain.proceed(request);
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
