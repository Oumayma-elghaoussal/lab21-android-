# TP 20 — Application Number Book avec Android, Contacts et API Distante via Retrofit

Ce laboratoire met en pratique la création d'une application Android moderne nommée **Number Book**. Cette application intègre la lecture sécurisée des contacts locaux du téléphone, l'utilisation de Retrofit pour consommer des services web RESTful, la sérialisation JSON, et la synchronisation/recherche bidirectionnelle avec un serveur de base de données distant.

---

## 🎯 Objectifs d'apprentissage

1. **Accès aux données système** : Utiliser `ContentResolver` et `ContactsContract` pour extraire les contacts de l'appareil.
2. **Gestion des Permissions** : Mettre en œuvre le modèle moderne d'autorisation dynamique (`ActivityResultLauncher` d'Android Jetpack) pour la permission dangereuse `READ_CONTACTS`.
3. **Communication Réseau REST** : Configurer et utiliser la bibliothèque **Retrofit** avec le convertisseur **Gson** pour envoyer et interroger des objets en JSON.
4. **Thread Asynchrone** : Éviter le blocage de l'interface graphique (NetworkOnMainThreadException) en exécutant les opérations réseau sur des threads secondaires via Retrofit (`enqueue`).
5. **Aesthetics & Dynamisme** : Construire une interface de liste RecyclerView élégante avec génération dynamique de couleurs d'avatar uniques basées sur le nom du contact.

---

## 🏗️ Architecture du Projet

Le projet applique une structure claire assurant la séparation des responsabilités :

```
com.example.roommvvmdemo
│
├── model
│   └── Contact.java          ← Modèle de données (JSON / Java)
│
├── api
│   ├── ContactApi.java       ← Interface des points de terminaison Retrofit
│   └── RetrofitClient.java   ← Singleton pour l'instance Retrofit
│
└── ui
    ├── MainActivity.java     ← Contrôleur principal (Permissions, Événements, UI)
    └── ContactAdapter.java   ← Adaptateur RecyclerView (Affichage premium)
```

---

## 🔄 Flux de Fonctionnement

```mermaid
graph TD
    A[Démarrage Application] --> B{Permission accordée ?}
    B -- Non --> C[Demande runtime READ_CONTACTS]
    C -- Accordé --> D[ContentResolver lit les contacts locaux]
    C -- Refusé --> E[Affiche Toast & Liste vide]
    B -- Oui --> D
    
    D --> F[Affichage dans le RecyclerView]
    
    G[Clic bouton 'Synchroniser'] --> H[Retrofit envoie POST /contacts/sync]
    H --> I[Serveur stocke dans la BD distante]
    
    J[Saisie Recherche + Clic OK] --> K[Retrofit envoie GET /contacts/search?query=...]
    K --> L[Mise à jour du RecyclerView avec les résultats de l'API]
```

> [!TIP]
> **Compatibilité Émulateur :** Si votre émulateur ne contient aucun contact enregistré, l'application le détecte intelligemment et injecte **5 contacts simulés** de démonstration. Cela vous permet de tester immédiatement les fonctionnalités de synchronisation réseau et de recherche sans configuration fastidieuse !

---

## ⚙️ Configuration du Serveur Distant (Backend)

Pour tester pleinement ce TP, vous avez besoin d'un serveur REST local. Vous trouverez ci-dessous deux implémentations simples et prêtes à l'emploi.

### Option A : Serveur Node.js (Express)
1. Installez Node.js sur votre machine.
2. Créez un fichier `server.js` et collez-y le code suivant :

```javascript
const express = require('express');
const app = express();
const PORT = 8080;

app.use(express.json());

// Base de données simulée en mémoire
let contactsDb = [
  { id: 1, name: "Alice Martin", phone: "+212 611-223344" },
  { id: 2, name: "Bob Dupont", phone: "+212 622-334455" }
];

// Envoi d'un contact unique
app.post('/api/contacts', (req, res) => {
  const { name, phone } = req.body;
  const newContact = { id: contactsDb.length + 1, name, phone };
  contactsDb.push(newContact);
  console.log("Contact ajouté :", newContact);
  res.status(201).json(newContact);
});

// Synchronisation en bloc
app.post('/api/contacts/sync', (req, res) => {
  const incomingContacts = req.body;
  if (Array.isArray(incomingContacts)) {
    incomingContacts.forEach(c => {
      // Évite les doublons basés sur le numéro
      if (!contactsDb.some(dbC => dbC.phone === c.phone)) {
        contactsDb.push({ id: contactsDb.length + 1, name: c.name, phone: c.phone });
      }
    });
    console.log(`Synchronisation réussie : ${incomingContacts.length} contacts reçus.`);
    res.status(200).send();
  } else {
    res.status(400).send("Format invalide, tableau requis.");
  }
});

// Recherche par nom ou numéro
app.get('/api/contacts/search', (req, res) => {
  const query = (req.query.query || '').toLowerCase();
  console.log("Recherche demandée :", query);
  const results = contactsDb.filter(c => 
    c.name.toLowerCase().includes(query) || 
    c.phone.includes(query)
  );
  res.json(results);
});

app.listen(PORT, () => {
  console.log(`Serveur Number Book démarré sur http://localhost:${PORT}`);
});
```

3. Exécutez le serveur en tapant dans votre terminal :
   ```bash
   npm install express
   node server.js
   ```

---

### Option B : Script PHP Simple
Si vous utilisez un serveur WampServer/XAMPP ou PHP local :
1. Créez un dossier `api` sous votre répertoire web (ex: `www/numberbook/api/`).
2. Créez un fichier `contacts/index.php` (ou utilisez un routeur) pour répondre aux requêtes :

```php
<?php
header("Content-Type: application/json");
$method = $_SERVER['REQUEST_METHOD'];
$db = new PDO('sqlite:contacts.db');
$db->exec("CREATE TABLE IF NOT EXISTS contacts (id INTEGER PRIMARY KEY, name TEXT, phone TEXT UNIQUE)");

if ($method === 'POST') {
    $input = json_decode(file_get_contents('php://input'), true);
    
    // Détection de synchronisation groupée
    if (isset($input[0])) { 
        $stmt = $db->prepare("INSERT OR IGNORE INTO contacts (name, phone) VALUES (?, ?)");
        foreach ($input as $c) {
            $stmt->execute([$c['name'], $c['phone']]);
        }
        http_response_code(200);
        echo json_encode(["status" => "success"]);
    } else {
        // Ajout individuel
        $stmt = $db->prepare("INSERT OR IGNORE INTO contacts (name, phone) VALUES (?, ?)");
        $stmt->execute([$input['name'], $input['phone']]);
        http_response_code(201);
        echo json_encode($input);
    }
} 
elseif ($method === 'GET' && isset($_GET['query'])) {
    $query = "%" . $_GET['query'] . "%";
    $stmt = $db->prepare("SELECT * FROM contacts WHERE name LIKE ? OR phone LIKE ?");
    $stmt->execute([$query, $query]);
    echo json_encode($stmt->fetchAll(PDO::FETCH_ASSOC));
}
?>
```

---

## 🧪 Scénarios de Test à Réaliser

### Test 1 : Demande d'autorisation au démarrage
1. Lancez l'application pour la première fois.
2. *Résultat attendu :* Une boîte de dialogue système s'affiche demandant l'accès aux contacts du téléphone.
3. Si vous **autorisez** : Les contacts sont chargés immédiatement.
4. Si vous **refusez** : L'interface affiche un statut d'erreur explicite, et la liste reste vide sans planter.

### Test 2 : Chargement et Affichage (RecyclerView)
1. Vérifiez la liste principale.
2. *Résultat attendu :* Les contacts sont affichés dans des cartes modernes avec un avatar circulaire. Chaque avatar a une couleur pastel distinctive générée dynamiquement à partir de son nom.

### Test 3 : Synchronisation vers le Serveur
1. Démarrez votre serveur local (Node.js ou PHP) sur votre machine.
2. Cliquez sur le bouton rouge **SYNCHRONISER**.
3. *Résultat attendu :* La barre de progression s'affiche brièvement. Un Toast de succès apparaît : "Base distante mise à jour avec succès !".
4. *Validation serveur :* Vérifiez la console de votre serveur Node.js ou la table SQLite PHP, vous verrez les contacts envoyés depuis le téléphone Android !

### Test 4 : Recherche Distante
1. Entrez un nom (ex: "Alice" ou "Oumayma") ou un début de numéro dans le champ de recherche supérieur.
2. Cliquez sur **OK**.
3. *Résultat attendu :* L'application interroge l'API distante. Le badge supérieur passe de **Mode Local** (bleu) à **Mode Recherche API** (rouge), et la liste n'affiche plus que les résultats trouvés dans la base distante !

### Test 5 : Retour au Mode Local
1. Videz le champ de recherche et cliquez sur **OK**, ou cliquez simplement sur **CHARGER CONTACTS**.
2. *Résultat attendu :* La liste repasse en mode local, le badge redevenant bleu (**Mode Local**), et tous les contacts du téléphone s'affichent à nouveau.



interface :

<img width="645" height="1023" alt="image" src="https://github.com/user-attachments/assets/e95a5683-8f8a-4315-a4c6-9e83b18730db" />


<img width="643" height="1022" alt="image" src="https://github.com/user-attachments/assets/5674dc78-fdeb-486f-a1d6-8901f21a7035" />
   

