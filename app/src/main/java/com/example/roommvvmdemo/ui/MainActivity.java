package com.example.roommvvmdemo.ui;

import android.Manifest;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.roommvvmdemo.R;
import com.example.roommvvmdemo.api.ContactApi;
import com.example.roommvvmdemo.api.RetrofitClient;
import com.example.roommvvmdemo.model.Contact;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private RecyclerView recyclerViewContacts;
    private ContactAdapter adapter;
    private TextInputEditText editTextSearch;
    private MaterialButton buttonSearch;
    private MaterialButton buttonLoadLocal;
    private MaterialButton buttonSync;
    private TextView textStatus;
    private TextView textBadgeStatus;
    private ProgressBar progressBar;

    private List<Contact> localContacts = new ArrayList<>();

    // Nouveau mécanisme recommandé par Android Jetpack pour gérer les permissions d'exécution
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    loadLocalContacts();
                } else {
                    Toast.makeText(this, "Accès aux contacts locaux refusé. Seule la recherche distante sera disponible.", Toast.LENGTH_LONG).show();
                    textStatus.setText("Permission d'accès aux contacts refusée.");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialisation des Vues
        recyclerViewContacts = findViewById(R.id.recycler_view_contacts);
        editTextSearch = findViewById(R.id.edit_text_search);
        buttonSearch = findViewById(R.id.button_search);
        buttonLoadLocal = findViewById(R.id.button_load_local);
        buttonSync = findViewById(R.id.button_sync);
        textStatus = findViewById(R.id.text_status);
        textBadgeStatus = findViewById(R.id.text_badge_status);
        progressBar = findViewById(R.id.progress_bar);

        // Configuration de la liste (RecyclerView)
        recyclerViewContacts.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewContacts.setHasFixedSize(true);
        adapter = new ContactAdapter();
        recyclerViewContacts.setAdapter(adapter);

        // Listeners
        buttonLoadLocal.setOnClickListener(v -> checkPermissionAndLoadContacts());
        buttonSync.setOnClickListener(v -> syncContactsToServer());
        buttonSearch.setOnClickListener(v -> {
            String query = editTextSearch.getText().toString().trim();
            searchRemoteContacts(query);
        });

        // Charger automatiquement au démarrage si la permission est déjà accordée
        checkPermissionAndLoadContacts();
    }

    /**
     * Vérifie la permission de lecture des contacts et procède au chargement
     */
    private void checkPermissionAndLoadContacts() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            loadLocalContacts();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS);
        }
    }

    /**
     * Lit les contacts physiques du téléphone en arrière-plan à l'aide d'un ContentResolver
     */
    private void loadLocalContacts() {
        progressBar.setVisibility(View.VISIBLE);
        textStatus.setText("Chargement des contacts locaux...");

        new Thread(() -> {
            List<Contact> contacts = new ArrayList<>();
            ContentResolver contentResolver = getContentResolver();
            
            // Requête sur le fournisseur de contacts d'Android
            Cursor cursor = contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                    },
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            );

            boolean isMocked = false;
            if (cursor != null) {
                try {
                    int nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
                    int numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);

                    while (cursor.moveToNext()) {
                        String name = cursor.getString(nameIndex);
                        String phone = cursor.getString(numberIndex);
                        if (name != null && phone != null) {
                            contacts.add(new Contact(name, phone));
                        }
                    }
                } finally {
                    cursor.close();
                }
            }

            // S'il n'y a aucun contact dans le téléphone (ex: Émulateur Android vide),
            // on injecte des contacts simulés pour que le TP soit directement testable !
            if (contacts.isEmpty()) {
                contacts.add(new Contact("Alice Martin", "+212 611-223344"));
                contacts.add(new Contact("Bob Dupont", "+212 622-334455"));
                contacts.add(new Contact("Charlie Laroui", "+212 633-445566"));
                contacts.add(new Contact("Driss Benjelloun", "+212 644-556677"));
                contacts.add(new Contact("Oumayma El Ghaoussal", "+212 655-667788"));
                isMocked = true;
            }

            final List<Contact> finalContacts = contacts;
            final boolean finalIsMocked = isMocked;

            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                localContacts = finalContacts;
                adapter.setContacts(finalContacts);
                
                if (finalIsMocked) {
                    textStatus.setText("Émulateur vide : 5 contacts simulés injectés pour tests.");
                } else {
                    textStatus.setText("Contacts locaux chargés (" + finalContacts.size() + ")");
                }
                
                textBadgeStatus.setText("Mode Local");
                textBadgeStatus.setBackgroundTintList(ColorStateList.valueOf(0xFF1A73E8)); // Google Blue
            });
        }).start();
    }

    /**
     * Envoie la liste des contacts locaux vers l'API distante avec Retrofit
     */
    private void syncContactsToServer() {
        if (localContacts.isEmpty()) {
            Toast.makeText(this, "Aucun contact à synchroniser. Chargez d'abord les contacts locaux.", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        textStatus.setText("Synchronisation vers le serveur...");

        ContactApi api = RetrofitClient.getContactApi();
        
        // Appel asynchrone via Retrofit en arrière-plan
        api.syncContacts(localContacts).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful()) {
                    textStatus.setText("Synchronisation réussie (" + localContacts.size() + " contacts)");
                    Toast.makeText(MainActivity.this, "Base distante mise à jour avec succès !", Toast.LENGTH_LONG).show();
                } else {
                    textStatus.setText("Erreur de synchronisation. Code : " + response.code());
                    Toast.makeText(MainActivity.this, "Échec serveur : " + response.code() + ". Vérifiez l'URL de l'API.", Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                textStatus.setText("Échec connexion : " + t.getMessage());
                Toast.makeText(MainActivity.this, "Connexion serveur impossible. Configurez l'adresse IP correcte.", Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Interroge l'API distante pour rechercher des contacts par nom ou numéro
     */
    private void searchRemoteContacts(String query) {
        if (query == null || query.trim().isEmpty()) {
            // Si la recherche est vide, on recharge la liste locale originale
            loadLocalContacts();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        textStatus.setText("Recherche de \"" + query + "\" sur le serveur...");

        ContactApi api = RetrofitClient.getContactApi();
        
        // Appel asynchrone à l'API distante pour la recherche
        api.searchContacts(query.trim()).enqueue(new Callback<List<Contact>>() {
            @Override
            public void onResponse(Call<List<Contact>> call, Response<List<Contact>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    List<Contact> results = response.body();
                    adapter.setContacts(results);
                    
                    textStatus.setText("Résultats distants pour \"" + query + "\" : " + results.size());
                    textBadgeStatus.setText("Mode Recherche API");
                    textBadgeStatus.setBackgroundTintList(ColorStateList.valueOf(0xFFEA4335)); // Rouge Coral Accent
                    
                    if (results.isEmpty()) {
                        Toast.makeText(MainActivity.this, "Aucun contact correspondant trouvé sur le serveur.", Toast.LENGTH_LONG).show();
                    }
                } else {
                    textStatus.setText("Erreur recherche. Code : " + response.code());
                    Toast.makeText(MainActivity.this, "Réponse d'erreur du serveur (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Contact>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                textStatus.setText("Échec connexion recherche : " + t.getMessage());
                Toast.makeText(MainActivity.this, "Erreur réseau. Recherche distante impossible.", Toast.LENGTH_LONG).show();
            }
        });
    }
}
