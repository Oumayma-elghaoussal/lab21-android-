package com.example.roommvvmdemo.api;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    // L'adresse IP 10.0.2.2 permet à l'émulateur Android de se connecter à localhost de la machine hôte
    public static final String BASE_URL = "http://10.0.2.2:8080/api/";
    
    private static Retrofit retrofit = null;

    public static Retrofit getClient() {
        if (retrofit == null) {
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    public static ContactApi getContactApi() {
        return getClient().create(ContactApi.class);
    }
}
