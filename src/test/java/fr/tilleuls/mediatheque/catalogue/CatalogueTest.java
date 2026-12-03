package fr.tilleuls.mediatheque.catalogue;

import fr.tilleuls.mediatheque.model.Document;
import fr.tilleuls.mediatheque.model.TypeDocument;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;

@Epic("Catalogue")
@Feature("Catalogue des documents")
class CatalogueTest {

    private final Catalogue catalogue = new Catalogue();

    private final Document miserables = new Document("L-00001", "Les Misérables", TypeDocument.LIVRE);
    private final Document petitPrince = new Document("L-00002", "Le Petit Prince", TypeDocument.LIVRE);
    private final Document asterix = new Document("B-00001", "Astérix chez les Bretons", TypeDocument.BD);

    CatalogueTest() {
        catalogue.ajouter(miserables);
        catalogue.ajouter(petitPrince);
        catalogue.ajouter(asterix);
    }

    @Test
    void la_recherche_ignore_les_majuscules_et_les_accents() {
        assertEquals(List.of(miserables), catalogue.rechercherParTitre("MISERABLES", 20));
        assertEquals(List.of(asterix), catalogue.rechercherParTitre("asterix", 20));
    }

    @Test
    void la_recherche_trouve_un_mot_au_milieu_du_titre() {
        assertEquals(List.of(petitPrince), catalogue.rechercherParTitre("petit", 20));
    }

    @Test
    void la_recherche_renvoie_au_plus_le_nombre_demande() {
        assertEquals(List.of(miserables, petitPrince), catalogue.rechercherParTitre("le", 2));
    }

    @Test
    void la_recherche_sans_resultat_renvoie_une_liste_vide() {
        assertEquals(List.of(), catalogue.rechercherParTitre("Germinal", 20));
    }

    @Test
    void on_trouve_un_document_par_son_code() {
        assertEquals(Optional.of(asterix), catalogue.parCode("B-00001"));
        assertEquals(Optional.empty(), catalogue.parCode("X-99999"));
    }

    @Test
    void chaque_operation_libere_le_catalogue_pour_les_threads_suivants() {
        Document germinal = new Document("L-00003", "Germinal", TypeDocument.LIVRE);
        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            dansUnAutreThread(() -> catalogue.parCode("L-00001"));
            dansUnAutreThread(() -> catalogue.ajouter(germinal));
            dansUnAutreThread(() -> catalogue.rechercherParTitre("germinal", 20));
            dansUnAutreThread(catalogue::taille);
            dansUnAutreThread(() -> catalogue.ajouter(germinal));
        });
        assertEquals(5, catalogue.taille());
    }

    private static void dansUnAutreThread(Runnable operation) throws Exception {
        CompletableFuture.runAsync(operation, runnable -> new Thread(runnable).start())
                .get(1, TimeUnit.SECONDS);
    }

    @Test
    void la_taille_compte_les_documents_ajoutes() {
        assertEquals(3, catalogue.taille());
    }
}
