package com.example.roommvvmdemo.api;

import com.example.roommvvmdemo.model.Contact;
import java.util.List;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface ContactApi {

    // Envoi d'un seul contact
    @POST("contacts")
    Call<Contact> addContact(@Body Contact contact);

    // Synchronisation en bloc (plus efficace pour envoyer toute la liste d'un coup)
    @POST("contacts/sync")
    Call<Void> syncContacts(@Body List<Contact> contacts);

    // Recherche de contacts (recherche générique par nom ou téléphone)
    @GET("contacts/search")
    Call<List<Contact>> searchContacts(@Query("query") String query);

    // Recherche alternative par nom ou téléphone séparés
    @GET("contacts")
    Call<List<Contact>> getContacts(
            @Query("name") String name,
            @Query("phone") String phone
    );
}
