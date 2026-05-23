package com.example.roommvvmdemo.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.roommvvmdemo.R;
import com.example.roommvvmdemo.model.Contact;
import java.util.ArrayList;
import java.util.List;

public class ContactAdapter extends RecyclerView.Adapter<ContactAdapter.ContactViewHolder> {

    private List<Contact> contacts = new ArrayList<>();

    public void setContacts(List<Contact> contacts) {
        this.contacts = contacts;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.contact_item, parent, false);
        return new ContactViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ContactViewHolder holder, int position) {
        Contact contact = contacts.get(position);
        
        holder.textName.setText(contact.getName());
        holder.textPhone.setText(contact.getPhone());

        // Génération de la lettre initiale pour l'avatar
        String firstLetter = "?";
        if (contact.getName() != null && !contact.getName().trim().isEmpty()) {
            firstLetter = contact.getName().trim().substring(0, 1).toUpperCase();
        }
        holder.textAvatarLetter.setText(firstLetter);

        // Affectation d'une couleur d'avatar unique basée sur le nom
        int avatarColor = getColorForName(contact.getName());
        holder.layoutAvatar.setBackgroundTintList(ColorStateList.valueOf(avatarColor));
    }

    @Override
    public int getItemCount() {
        return contacts.size();
    }

    /**
     * Calcule une couleur pastel harmonieuse à partir du hash du nom du contact
     */
    private int getColorForName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return 0xFF718096; // Couleur grise par défaut
        }
        
        int hash = name.hashCode();
        
        // Palette de couleurs premium et modernes (Material 3 harmonisés)
        int[] premiumPalette = {
            0xFF1A73E8, // Bleu Royal Google
            0xFF34A853, // Vert Forêt Google
            0xFFFBBC05, // Ambre Google
            0xFFEA4335, // Rouge/Corail Google
            0xFF8F00FF, // Violet Electrique
            0xFF00ACC1, // Cyan Profond
            0xFFF43F5E, // Rose Vif
            0xFF10B981, // Emeraude
            0xFF8B5CF6, // Mauve
            0xFFEC4899, // Rose Fuchsia
            0xFF0284C7, // Bleu Ciel
            0xFFD97706  // Orange Sombre
        };

        int index = Math.abs(hash) % premiumPalette.length;
        return premiumPalette[index];
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {
        FrameLayout layoutAvatar;
        TextView textAvatarLetter;
        TextView textName;
        TextView textPhone;

        public ContactViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutAvatar = itemView.findViewById(R.id.layout_avatar);
            textAvatarLetter = itemView.findViewById(R.id.text_avatar_letter);
            textName = itemView.findViewById(R.id.text_contact_name);
            textPhone = itemView.findViewById(R.id.text_contact_phone);
        }
    }
}
