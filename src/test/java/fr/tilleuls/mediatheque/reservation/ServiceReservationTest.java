package fr.tilleuls.mediatheque.reservation;

import fr.tilleuls.mediatheque.emprunt.EmpruntRepository;
import fr.tilleuls.mediatheque.emprunt.EmpruntRepositoryEnMemoire;
import fr.tilleuls.mediatheque.model.Adherent;
import fr.tilleuls.mediatheque.model.Categorie;
import fr.tilleuls.mediatheque.model.Document;
import fr.tilleuls.mediatheque.model.Emprunt;
import fr.tilleuls.mediatheque.model.Reservation;
import fr.tilleuls.mediatheque.model.StatutReservation;
import fr.tilleuls.mediatheque.model.TypeDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.qameta.allure.Epic;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;

@Epic("Réservations")
class ServiceReservationTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private static final LocalDate MARDI_10_NOVEMBRE = LocalDate.of(2026, 11, 10);
    private static final LocalDate JEUDI_12_NOVEMBRE = LocalDate.of(2026, 11, 12);
    private static final LocalDate MARDI_17_NOVEMBRE = LocalDate.of(2026, 11, 17);
    private static final LocalDate JEUDI_19_NOVEMBRE = LocalDate.of(2026, 11, 19);
    private static final LocalDate MARDI_24_NOVEMBRE = LocalDate.of(2026, 11, 24);
    private static final LocalDate MERCREDI_25_NOVEMBRE = LocalDate.of(2026, 11, 25);

    private final EmpruntRepository emprunts = new EmpruntRepositoryEnMemoire();
    private final ReservationRepository reservations = new ReservationRepositoryEnMemoire();

    private final Adherent dupont = new Adherent("A-0001", "Mme Dupont", Categorie.ADULTE);
    private final Adherent petit = new Adherent("A-0002", "M. Petit", Categorie.ADULTE);
    private final Adherent leroy = new Adherent("A-0003", "Mme Leroy", Categorie.ADULTE);
    private final Adherent lea = new Adherent("E-0004", "Léa", Categorie.ENFANT);

    private final Document miserables = livre("L-0001", "Les Misérables");

    @BeforeEach
    void dupontALesMiserables() {
        emprunter(dupont, miserables);
    }

    @Story("R1")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void un_document_emprunte_peut_etre_reserve_et_la_reservation_est_en_attente() {
        Reservation reservation = serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);

        assertEquals(StatutReservation.EN_ATTENTE, reservation.statut());
        assertEquals(MARDI_10_NOVEMBRE, reservation.dateReservation());
        assertEquals(List.of(reservation), reservations.duDocument("L-0001"));
    }

    @Story("R1")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void un_document_disponible_en_rayon_ne_peut_pas_etre_reserve() {
        Document enRayon = livre("L-0099", "Le Comte de Monte-Cristo");

        assertThrows(ReservationRefuseeException.class,
                () -> serviceLe(MARDI_10_NOVEMBRE).reserver(petit, enRayon));
        assertTrue(reservations.toutes().isEmpty());
    }

    @Story("R1")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void on_ne_peut_pas_reserver_un_document_qu_on_a_soi_meme_emprunte() {
        assertThrows(ReservationRefuseeException.class,
                () -> serviceLe(MARDI_10_NOVEMBRE).reserver(dupont, miserables));
    }

    @Story("R2")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void on_ne_peut_pas_reserver_deux_fois_le_meme_document() {
        ServiceReservation service = serviceLe(MARDI_10_NOVEMBRE);
        service.reserver(petit, miserables);

        assertThrows(ReservationRefuseeException.class, () -> service.reserver(petit, miserables));
    }

    @Story("R2")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void on_peut_reserver_a_nouveau_apres_une_reservation_expiree() {
        serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);
        serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables);
        serviceLe(MERCREDI_25_NOVEMBRE).expirerReservations();
        emprunter(leroy, miserables);

        Reservation nouvelle = serviceLe(MERCREDI_25_NOVEMBRE).reserver(petit, miserables);

        assertEquals(StatutReservation.EN_ATTENTE, nouvelle.statut());
    }

    @Story("R3")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void un_adulte_peut_avoir_trois_reservations_en_cours_mais_pas_quatre() {
        ServiceReservation service = serviceLe(MARDI_10_NOVEMBRE);
        for (int i = 2; i <= 4; i++) {
            service.reserver(petit, documentEmprunteParDupont("L-000" + i));
        }
        Document quatrieme = documentEmprunteParDupont("L-0005");

        assertThrows(ReservationRefuseeException.class, () -> service.reserver(petit, quatrieme));
    }

    @Story("R3")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void un_enfant_ne_peut_avoir_qu_une_reservation_en_cours() {
        ServiceReservation service = serviceLe(MARDI_10_NOVEMBRE);
        service.reserver(lea, miserables);
        Document deuxieme = documentEmprunteParDupont("L-0002");

        assertThrows(ReservationRefuseeException.class, () -> service.reserver(lea, deuxieme));
    }

    @Story("R3")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void une_reservation_disponible_compte_dans_le_quota() {
        serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);
        serviceLe(MARDI_10_NOVEMBRE).reserver(petit, documentEmprunteParDupont("L-0002"));
        serviceLe(MARDI_10_NOVEMBRE).reserver(petit, documentEmprunteParDupont("L-0003"));
        serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables);
        Document quatrieme = documentEmprunteParDupont("L-0004");

        assertThrows(ReservationRefuseeException.class,
                () -> serviceLe(JEUDI_19_NOVEMBRE).reserver(petit, quatrieme));
    }

    @Story("R4")
    @Story("R5")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void au_retour_la_plus_ancienne_reservation_devient_disponible() {
        Reservation dePetit = serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);
        Reservation deLeroy = serviceLe(JEUDI_12_NOVEMBRE).reserver(leroy, miserables);

        Optional<Reservation> miseADisposition = serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables);

        assertEquals(Optional.of(dePetit), miseADisposition);
        assertEquals(StatutReservation.DISPONIBLE, dePetit.statut());
        assertEquals(StatutReservation.EN_ATTENTE, deLeroy.statut());
    }

    @Story("R6")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void la_date_limite_de_retrait_est_le_jour_du_retour_plus_trois_jours() {
        serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);

        Reservation reservation = serviceLe(MARDI_17_NOVEMBRE).documentRendu(miserables).orElseThrow();

        assertEquals(LocalDate.of(2026, 11, 20), reservation.dateLimiteRetrait());
    }

    @Story("R6")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void une_date_limite_qui_tombe_un_dimanche_est_reportee_au_mardi() {
        serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);

        Reservation reservation = serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables).orElseThrow();

        assertEquals(MARDI_24_NOVEMBRE, reservation.dateLimiteRetrait());
    }

    @Story("R7")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void un_document_rendu_sans_reservation_ne_change_rien() {
        Reservation autreDocument = serviceLe(MARDI_10_NOVEMBRE).reserver(petit, documentEmprunteParDupont("L-0002"));

        assertEquals(Optional.empty(), serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables));
        assertEquals(StatutReservation.EN_ATTENTE, autreDocument.statut());
    }

    @Story("R8")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void une_reservation_reste_valable_le_jour_de_sa_date_limite() {
        Reservation reservation = serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);
        serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables);

        List<Reservation> expirees = serviceLe(MARDI_24_NOVEMBRE).expirerReservations();

        assertTrue(expirees.isEmpty());
        assertEquals(StatutReservation.DISPONIBLE, reservation.statut());
    }

    @Story("R8")
    @Severity(SeverityLevel.NORMAL)
    @Test
    void une_reservation_non_retiree_expire_le_lendemain_de_sa_date_limite() {
        Reservation reservation = serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);
        serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables);

        List<Reservation> expirees = serviceLe(MERCREDI_25_NOVEMBRE).expirerReservations();

        assertEquals(List.of(reservation), expirees);
        assertEquals(StatutReservation.EXPIREE, reservation.statut());
    }

    @Story("R9")
    @Severity(SeverityLevel.CRITICAL)
    @Test
    void exemple_de_la_spec_la_reservation_suivante_prend_le_relais() {
        Reservation dePetit = serviceLe(MARDI_10_NOVEMBRE).reserver(petit, miserables);
        Reservation deLeroy = serviceLe(JEUDI_12_NOVEMBRE).reserver(leroy, miserables);
        serviceLe(JEUDI_19_NOVEMBRE).documentRendu(miserables);

        serviceLe(MERCREDI_25_NOVEMBRE).expirerReservations();

        assertEquals(StatutReservation.EXPIREE, dePetit.statut());
        assertEquals(StatutReservation.DISPONIBLE, deLeroy.statut());
        assertEquals(LocalDate.of(2026, 11, 28), deLeroy.dateLimiteRetrait());
    }

    private ServiceReservation serviceLe(LocalDate jour) {
        Clock horloge = Clock.fixed(jour.atStartOfDay(PARIS).toInstant(), PARIS);
        return new ServiceReservation(reservations, emprunts, horloge);
    }

    private void emprunter(Adherent adherent, Document document) {
        emprunts.enregistrer(new Emprunt(adherent, document, LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 24)));
    }

    private Document documentEmprunteParDupont(String code) {
        Document document = livre(code, "Livre " + code);
        emprunter(dupont, document);
        return document;
    }

    private static Document livre(String code, String titre) {
        return new Document(code, titre, TypeDocument.LIVRE);
    }
}
