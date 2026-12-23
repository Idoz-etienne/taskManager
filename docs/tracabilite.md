# Traçabilité tests ↔ user stories

Chaque test automatique et les user stories qu'il couvre. Mise à jour à chaque incrément (règle de régression du [README](../README.md#tests-et-régression)).


## Tests système (émulateur)

| Test | User stories |
|---|---|
| `DemoScenarioTest.demo_creer_voir_cocher_annuler` | US-01, US-02, US-11, US-12, US-13 |
| `DemoScenarioTest.accueil_vide_affiche_la_semaine_et_un_message_neutre` | US-11, US-13 |
| `DemoScenarioTest.retour_sans_enregistrer_ne_cree_rien` | US-01 |
| `DemoScenarioTest.tache_d_un_autre_jour_visible_dans_sa_semaine_seulement` | US-11, US-13 |
| `Increment2ScenarioTest.demo_creneau_hebdomadaire_puis_jour_fixe` | US-03, US-04, US-14, US-15 |
| `Increment2ScenarioTest.date_fixe_mensuelle_visible_le_mois_suivant` | US-03 |
| `Increment2ScenarioTest.modifier_une_tache_sans_toucher_au_passe` | US-08, US-09 |
| `Increment2ScenarioTest.supprimer_une_tache_garde_l_historique` | US-08, US-10 |
| `Increment2ScenarioTest.mes_taches_recherche_et_filtres` | US-08 |
| `Increment2ScenarioTest.exporter_mes_donnees_en_json` | US-34 |
| `Increment3ScenarioTest.demo_flexible_decalee_deux_fois_puis_rouge_ferme_rouge_le_lendemain` | US-05, US-11, US-19, US-20, US-21 |
| `Increment3ScenarioTest.date_ferme_proposee_seulement_pour_une_date_fixe` | US-05 |
| `Increment3ScenarioTest.creneau_en_retard_sur_aujourd_hui_puis_fait_d_un_swipe` | US-11, US-12, US-22 |
| `Increment3ScenarioTest.creneau_en_retard_manque_au_debut_de_l_occurrence_suivante` | US-19, US-22 |
| `Increment3ScenarioTest.rattrapage_apres_plusieurs_jours_sans_ouvrir_l_app` | US-19, US-20 |
| `Increment3ScenarioTest.nouvelle_tache_depuis_mes_taches` | US-01, US-08 (bouton « + Nouvelle tâche ») |
| `Increment4ScenarioTest.demo_rappel_un_jour_avec_tache_aucun_un_jour_sans` | US-23 |
| `Increment4ScenarioTest.rappel_a_l_heure_de_l_alarme_du_reveil` | US-24 |
| `Increment4ScenarioTest.une_vraie_alarme_declenche_le_rappel` | US-23 (alarme Android réelle → notification) |
| `Increment4ScenarioTest.le_rappel_est_reprogramme_au_redemarrage_et_aux_changements_d_alarme` | US-23, US-24 |
| `Increment4ScenarioTest.demo_decalage_notifie_puis_deja_faite` | US-20, US-25 |
| `Increment4ScenarioTest.cocher_dans_l_app_retire_la_notification_de_decalage` | US-12, US-25 |
| `Increment4ScenarioTest.appui_sur_le_rappel_ouvre_la_liste_du_jour` | US-11, US-23 |
| `Increment5ScenarioTest.demo_absence_de_10_jours_balai_gris_mensuelle_a_arbitrer` | US-26, US-27, US-29, US-31, US-33 (liste du jour), sélecteur de plage |
| `Increment5ScenarioTest.creneau_choisi_sur_le_calendrier_et_faisable_hors_domicile` | US-04, US-06, sélecteur de plage |
| `Increment5ScenarioTest.conflit_date_ferme_option_grisee_expliquee_puis_manquee` | US-30, US-31 |
| `Increment5ScenarioTest.supprimer_l_absence_remet_les_taches` | US-26, US-29 |
| `Increment6ScenarioTest.demo_vue_mois_jours_voisins_estompes_et_navigation` | US-16 |
| `Increment6ScenarioTest.bonjour_avec_le_prenom_saisi_dans_les_reglages_et_message_du_jour` | US-17 |
| `Increment6ScenarioTest.choisir_sa_gommette_parmi_les_couples_libres` | US-07 |
| `Increment6ScenarioTest.bouton_plus_pre_rempli_sur_la_semaine_affichee_tache_puis_absence` | US-18, US-26, US-27 |
| `Increment6ScenarioTest.restaurer_une_sauvegarde_apres_confirmation` | US-35 |
| `Increment6ScenarioTest.fichier_invalide_refuse_sans_rien_changer` | US-35 |
| `AheadScenarioTest.prise_d_avance_marquer_faite_depuis_la_fenetre_du_jour_sans_remettre_a_faire` | US-36, US-13 |
| `AheadScenarioTest.prise_d_avance_prochaine_fois_seulement_et_7_jours_au_plus` | US-36 |
| `AheadScenarioTest.prise_d_avance_bandeau_annuler` | US-36 |
| `AheadScenarioTest.prise_d_avance_le_jour_venu_la_tache_n_est_plus_a_faire` | US-36, US-11, US-20 |
| `Increment7ScenarioTest.demo_glisser_sur_le_calendrier_change_de_semaine_puis_de_mois` | US-43, US-16 |
| `Increment7ScenarioTest.calendrier_et_liste_du_jour_a_faire_avant_faites` | US-37 |
| `Increment7ScenarioTest.hachures_sous_la_lettre_du_jour_jusqu_en_bas_de_la_semaine` | US-41, US-27 |
| `Increment7ScenarioTest.legende_des_absences_masquee_et_memorisee` | US-45 |
| `Increment7ScenarioTest.absences_repliees_pendant_la_saisie_puis_redepliees` | US-42, US-26 |
| `Increment7ScenarioTest.absences_formulaire_en_haut_de_l_ecran` | US-42 (0.7.1), US-26 |
| `Increment7ScenarioTest.absences_par_le_menu_un_bouton_ouvre_le_formulaire_annuler_ferme_le_clavier` | US-42, US-26 (0.8.1) |
| `Increment7ScenarioTest.absences_depuis_le_bouton_plus_le_curseur_est_dans_le_nom` | US-18, US-26 (0.8.1) |
| `Increment7ScenarioTest.demo_a_1_h_du_matin_on_coche_encore_la_veille_puis_4_h_change_de_jour` | US-38, US-12, US-20 |
| `Increment7ScenarioTest.notification_par_tache_bouton_fait_et_bouton_decaler` | US-44, US-23 |
| `DebugToolsSystemTest.demo_plus_un_jour_decalage_notifie_puis_deja_faite` (mis à jour : boutons de la notification) | US-25, US-44 |
| `Increment8ScenarioTest.demo_creer_des_categories_les_affecter_puis_verifier_mes_taches` | US-46, US-47, US-48, US-49, US-50 |
| `Increment8ScenarioTest.changer_la_forme_d_une_categorie_sauf_taches_changees_a_la_main` | US-46, US-49 |
| `Increment8ScenarioTest.nom_en_double_refuse` | US-47 |
| `Increment8ScenarioTest.supprimer_une_categorie_ses_taches_passent_sans_categorie` | US-51 |
| `Increment8ScenarioTest.formulaire_bouton_plus_au_debut_et_puces_sur_deux_lignes` | US-48 (correctif 0.8.1) |
| `Increment9ScenarioTest.statistiques_compteurs_top_et_moment_a_venir` | US-53, US-55, US-56 |
| `Increment9ScenarioTest.statistiques_vides_sans_reproche` | US-53 |
| `Increment9ScenarioTest.absences_hachurees_dans_les_barres` | US-54 (variante A) |
| `Increment9ScenarioTest.accueil_en_retard_puis_message_apres_une_tache_faite` | US-57, US-58 |
| `DemoScenarioTest`, `AheadScenarioTest` (mis à jour : la confirmation se termine par un message) | US-58 |
| `DatabaseSchemaTest` (migrations v1 → v2, v2 → v3, v3 → v4 et v4 → v5 avec données) | T-01, US-06, incrément 8 |
| `AppIdentitySystemTest` (nom « Hokori » et icône dans le lanceur) | — (identité de l'app) |
| `PastDateScenarioTest.date_fixe_les_jours_passes_sont_grises_dans_le_calendrier` | US-01, US-61 (correctif 0.6.1, calendrier 0.10.0) |
| `PastDateScenarioTest.creneau_choisi_sur_le_calendrier_puis_enregistre` | US-04, US-61 |
| `PastDateScenarioTest.bouton_plus_depuis_une_semaine_passee_ouvre_le_mois_du_jour_sans_date` | US-18, US-61 |
| `PastDateScenarioTest.modifier_une_tache_ancienne_sans_changer_sa_date` | US-09 (correctif 0.6.1) |
| `Increment10ScenarioTest.sans_date_grise_puis_creneau_de_10_jours_toutes_les_2_semaines` | US-61, US-62, US-63 |
| `Increment10ScenarioTest.retoucher_effacer_et_creneau_sur_deux_mois` | US-61 |
| `Increment10ScenarioTest.jour_d_absence_hors_domicile_coche_d_office_et_verrouille` | US-64, US-06 |
| `Increment10ScenarioTest.accueil_bon_retour_a_la_premiere_ouverture_apres_l_absence` | US-57 (choix PR 20 n° 5) |
| `Increment11ScenarioTest.galerie_vide_sans_heritage` | BAD-04 |
| `Increment11ScenarioTest.popin_a_l_ouverture_puis_galerie_et_fiche` | BAD-06, BAD-04, BAD-05 |
| `Increment11ScenarioTest.popin_fermee_ne_revient_pas` | BAD-06 |
| `Increment11ScenarioTest.popin_plus_n_puis_heritage_dans_la_galerie` | BAD-06, BAD-04, BAD-08 |
| `Increment11ScenarioTest.formulaire_astuce_puis_erreur_de_date` | FORM-02 |
| `Increment11ScenarioTest.formulaire_astuce_sur_les_absences` | FORM-02 |
| `Increment11ScenarioTest.formulaire_toucher_le_calendrier_ferme_le_clavier` | FORM-01 |
| `DatabaseSchemaTest.migration_5_6_badges_vides_et_occurrences_intactes` | BAD-03 |
| `Increment12ScenarioTest.palier_0_design_d_origine` | ECL-01 |
| `Increment12ScenarioTest.bandeau_puis_choix_de_la_gommette` | ECL-08, ECL-06, ECL-02, ECL-03, ECL-04 |
| `Increment12ScenarioTest.palier_6_teinte_de_l_en_tete` | ECL-07, ECL-08 |
| `Increment12ScenarioTest.interrupteur_eclat` | ECL-09 |
| `Increment12ScenarioTest.annonce_dans_la_popin_de_badge` | ECL-08, ECL-01 |
| `Increment12ScenarioTest.sauvegarde_dans_les_reglages` | Sauvegarde dans Réglages |
| `Increment13ScenarioTest.prenom_20_caracteres_et_bouton_disquette` | FIN-03 |
| `Increment13ScenarioTest.palier_4_pas_de_choix_du_fond` | ECL-11 |
| `Increment13ScenarioTest.palier_5_fond_gommettes` | ECL-11 |
| `Increment13ScenarioTest.creneau_une_gommette_badge_et_absence` | CRE-05, CRE-01, CRE-02 |
| `Increment13ScenarioTest.rattraper_une_manquee_puis_annuler` | RAT-01 |
| `Increment13ScenarioTest.plus_de_rattrapage_apres_7_jours` | RAT-02 |
| `DatabaseSchemaTest.migration_6_7_rattrapage_vide_et_occurrences_intactes` | RAT-04 |
| `Increment2ScenarioTest.demo_creneau_hebdomadaire_puis_jour_fixe` (mis à jour) | CRE-01, CRE-04, US-15 |
| `Increment3ScenarioTest.creneau_en_retard_sur_aujourd_hui_puis_fait_d_un_swipe` (mis à jour) | CRE-03, US-22 |

## Tests unitaires (incrément 1)

| Classe | User stories |
|---|---|
| `core` `StickerAllocatorTest` | US-02 |
| `core` `TaskRulesTest` | US-01 (nom obligatoire), T-02 (occurrences) |
| `core` `PlannerTest` | US-11, US-12, US-13 |
| `app` `TaskRepositoryTest` | US-01, US-02, US-11, US-12 |
| `app` `CreateTaskViewModelTest` | US-01, US-02 |
| `app` `HomeViewModelTest` | US-11, US-12, US-13 |
| `app` `AppIdentityTest` | — (identité de l'app) |

## Tests unitaires (incrément 2)

| Classe | User stories |
|---|---|
| `core` `RecurrenceTest` | US-03, US-04 (calcul des occurrences, 31 du mois, 5ᵉ jour de semaine, validation) |
| `core` `RescheduleTest` | US-09 (passé conservé, futur recalculé) |
| `core` `SlotPlannerTest` | US-14, US-15 |
| `app` `RecurringTaskRepositoryTest` | US-03, US-04, US-08, US-09, US-10, US-15, US-34 |
| `app` `TaskFormViewModelTest` | US-03, US-04, US-09, US-10 |
| `app` `TaskListViewModelTest` | US-08 |
| `app` `BackupViewModelTest` | US-34 |

## Tests unitaires (incrément 3)

| Classe | User stories |
|---|---|
| `core` `DelayEngineTest` | US-05, US-19 (rattrapage = passages quotidiens), US-20, US-21, US-22 |
| `core` `LatePlannerTest` | US-11, US-20 (fantômes), US-22 (retard sur aujourd'hui, contour) |
| `core` `SlotPlannerTest` (mis à jour) | US-22 : un créneau terminé non fait reste dans la liste du jour |
| `app` `DelayRepositoryTest` | US-05, US-19, US-20, US-21, US-22, US-10 (retards effacés), US-34 (clés `firm`, `shifts`) |
| `app` `TaskFormViewModelTest` | US-05 |
| `app` `HomeViewModelTest` | US-19 (changement de jour), US-20, US-22 |

## Tests unitaires (incrément 4)

| Classe | User stories |
|---|---|
| `core` `ReminderPolicyTest` | US-23 (une fois par jour, rattrapage le jour même), US-24 (alarme du jour, sinon 9 h 30) |
| `core` `ShiftNoticeTest` | US-25 (décalages à notifier, « Déjà faite » à la date d'origine) |
| `app` `NotificationRepositoryTest` | US-23 (liste du rappel), US-25 (avis de décalage, « Déjà faite », avis retiré en cochant) |
| `app` `DailyReminderTest` | US-23, US-24, US-25 (vrais gestionnaires de notifications et d'alarmes simulés par Robolectric) |
| `app` `NotificationTextsTest` | US-23, US-25 (textes) |

## Tests unitaires (incrément 5)

| Classe | User stories |
|---|---|
| `core` `AbsenceEngineTest` | US-06, US-28, US-29, US-30, US-31 (options grisées, choix par défaut), US-32 (échéance) |
| `core` `AbsenceCalendarTest` | US-26 (validation, liste 30 jours / plus tard), US-27 (rotation des hachures), US-33 (premier jour) |
| `core` `AbsencePlannerTest` | US-28 (gommettes masquées les jours d'absence), US-29 (créneau annulé), US-33 (liste du jour), US-20 (pas de décalage dans une absence) |
| `core` `RangeSelectionTest` | US-04, US-26 (sélecteur de plage) |
| `app` `AbsenceRepositoryTest` | US-06, US-10, US-20, US-26, US-28 à US-33, US-34 (clés d'export) |
| `app` `AbsencesViewModelTest` | US-06, US-26, US-31, sélecteur de plage |
| `app` `AbsenceNotificationTest` | US-33 (premier jour, silence pendant l'absence, notification de conflits) |

## Tests unitaires (incrément 6)

| Classe | User stories |
|---|---|
| `core` `ComfortTest` | US-16 (grille du mois), US-17 (jamais deux fois de suite le même message), US-07 (couples libres, doublon si tout est pris), US-18 (dates proposées) |
| `app` `ImportRepositoryTest` | US-35 (export → import identique, remplacement, statuts remis au jour, ancienne version acceptée, fichiers invalides refusés sans rien changer), US-07 (gommette choisie, prise refusée) |
| `app` `ComfortViewModelTest` | US-16 (bascule et navigation), US-17 (prénom, message du jour, réglage), US-18 (tâche et absence pré-remplies), US-07 (sélecteur), US-35 (lecture, confirmation, annulation, refus) |

Tests système existants mis à jour : le bouton + ouvre désormais un menu (« Ajouter » › « Nouvelle tâche »).

## Tests unitaires (correctif 0.6.1 : pas de tâche dans le passé)

| Classe | User stories |
|---|---|
| `core` `PastDateRulesTest` | US-01, US-04 (date fixe passée, créneau terminé, créneau en cours permis), US-09 (dates d'origine acceptées, autre date passée refusée), US-18 (jamais de date passée proposée) |
| `core` `ComfortTest` (mis à jour) | US-18 : depuis une semaine passée, aujourd'hui est proposé |
| `app` `PastDateFormViewModelTest` | US-01, US-04 (enregistrement bloqué), US-09 (tâche ancienne renommée sans toucher à sa date, autre date passée refusée), US-18 (formulaire pré-rempli) |

## Tests unitaires (prise d'avance, US-36)

| Classe | User stories |
|---|---|
| `core` `AheadRulesTest` | US-36 (prochaine seulement, 7 jours au plus, retard prioritaire, annulées et manquées ignorées, dernière faite en avance seule annulable) |
| `app` `AheadRepositoryTest` | US-36 (prochaine seulement, 7 jours au plus, annulation juste après), US-11, US-20, US-22 (ni dans le jour, ni décalée, ni en retard), US-31 (conflit effacé puis rétabli) |

## Tests unitaires (incrément 7, ergonomie)

| Classe | User stories |
|---|---|
| `core` `AppDayTest` | US-38 (avant 4 h = veille, 4 h pile = nouveau jour, semaine, mois et année, horloge de test) |
| `core` `ReminderPolicyTest` (6 cas ajoutés) | US-38, US-23, US-24 (rappel à 1 h, 3 h 59, 4 h ; rattrapage de la veille avant 4 h seulement ; réveil avant 4 h ignoré) |
| `core` `SimulatedTimeTest` (cas ajoutés) | Outils de test : décalage en minutes, « aller à la prochaine HH:MM » |
| `core` `ErgonomieTest` | US-37 (ordre retard › à faire › faites › autres), US-44 (Décaler : flexible du jour, limite de 2, occurrence suivante, absence, refus ferme / créneau) |
| `app` `DayBoundaryRepositoryTest` | US-38 (cocher à 1 h, flexible décalée à 4 h pas à 3 h 59, ferme manquée à 4 h, créneau en retard à 4 h, dimanche 1 h), US-39 (heure de réalisation = heure de l'app), US-44 (Décaler en base) |
| `app` `TaskNotificationsTest` | US-44 (résumé + une notification par tâche, boutons selon la tâche, Fait, Décaler, Fait à 1 h, décalage à 4 h), US-40 (aucune notification de conflit, canal supprimé), US-38 (rappel la nuit) |
| `app` `ErgonomieViewModelTest` | US-37 (ordre dans le calendrier), US-38 (accueil à 1 h puis 4 h, semaine du lundi 1 h), US-45 (légende de la période, état mémorisé), US-42 (repliée pendant la saisie, modification, bouton +, annulation, erreur) |
| `app` `AbsenceNotificationTest` (mis à jour) | US-40 : un conflit ne notifie plus |
| `app` `DebugToolsTest` (cas ajoutés) | US-38 via les outils : aller à 1 h, 3 h 59 puis 4 h, ± 1 h, ancien réglage relu, libellés |

## Tests unitaires (incrément 8, catégories)

| Classe | User stories |
|---|---|
| `core` `ChipRowsTest` | US-48 (0.8.1 : une ligne jusqu'à 3 puces, sinon 2 lignes) |
| `core` `CategoryRulesTest` | US-47 (nom vide, trop long, doublon insensible à la casse et aux accents, forme proposée, au-delà de 8), US-49 (couleur gardée, couleur libre de la forme, doublon), US-50 (sections, ordre, « Sans catégorie ») |
| `app` `CategoryRepositoryTest` | US-46, US-47 (créer, renommer, doublons), US-48, US-49 (forme de la catégorie, forme changée à la main, propagation, changement de catégorie), US-51 (suppression), US-52 (export, import, ancien export, refus) |
| `app` `CategoryViewModelTest` | US-48 (choix et création depuis le formulaire, modification), US-49, US-50 (groupes et filtres, catégorie filtrée supprimée), US-46, US-47 (écran de gestion) |

## Tests unitaires (incrément 9, Motivation A)

| Classe | User stories |
|---|---|
| `core` `StatsTest` | US-53 (compteurs, frontière de 4 h, sans heure, cochée en avance, vide), US-54 (8 semaines, jours d'absence jusqu'à aujourd'hui), US-55 (catégories, catégorie supprimée, top 3 actif, égalités, nom actuel), US-56 (tranches horaires, seuil de 20, égalité) |
| `core` `HistorySampleTest` | Outils de test (0.9.0 : 60 tâches ; 100 depuis la 0.10.0, voir ci-dessous) |
| `core` `EncouragementsTest` | US-57 (26 messages sans doublon ni « manqué » ni « bravo », priorités retour d'absence › retard › 1er du mois › lundi, 3 jours après l'absence, retard détecté), US-58 (messages à la suite) |
| `app` `MotivationTest` | US-53 à US-56 en base (cocher, annuler, tâche supprimée, catégories, heure de l'app, absences A/B, historique fictif), US-57 (accueil ordinaire, retard, lundi, retour d'absence), US-58 |

## Tests unitaires (incrément 10, formulaire date / créneau)

| Classe | User stories |
|---|---|
| `core` `TaskFormTest` | US-61 (1, 2, 3 touchers, ordre des bornes, désélection, deux mois, jours passés), US-62 (onglets ↔ récurrence, minimum de semaines, 28 jours pour le mois), US-63 (3 prochaines occurrences), US-64 (date fixe ou créneau entier dans une absence, absences accolées) |
| `app` `TaskFormIncrement10Test` | US-61 (sans date, Effacer, changement de mois), US-62/63 (4e jeudi enregistré), US-64 (coché d'office, verrou et message, créneau partiel), textes du formulaire |
| `app` `TaskFormViewModelTest`, `CreateTaskViewModelTest`, `PastDateFormViewModelTest`, `CategoryViewModelTest`, `ComfortViewModelTest` | US-01 à US-10, US-18, US-48 adaptés au calendrier (formulaire neuf sans date, jours passés ignorés, compteur de semaines 1 à 52) |
| `core` `StatsTest` (inc.10) | US-53 : jour prévu (date fixe, cochée en avance, faite en retard, créneau : jour où il a été fait) |
| `core` `HistorySampleTest` (inc.10) | Outils de test : 100 tâches, 70 faites (dont décalées), 25 manquées, 5 en retard aujourd'hui |
| `core` `EncouragementsTest` (inc.10) | US-57 : priorité retour › 1er du mois › lundi › retard, retour à la 1re ouverture et toute la journée, mise en place ; US-58 : tirage au hasard sans répétition ; 2 messages reformulés |
| `app` `MotivationTest` (inc.10) | Variante A, historique à 100 tâches en base, retour d'absence 6 jours après, lundi avant retard, petit mot au hasard |
| `app` `DebugToolsTest` (inc.10) | « Générer un historique » : 100 tâches, 4 tâches « (test) », retards du jour |

## Tests unitaires (incrément 11, badges)

| Classe | User stories |
|---|---|
| `core` `BadgeEngineTest` | BAD-01 (catalogue, chaque critère gagné / pas encore, règle des 75 %, jour prévu, frontière 4 h, 31 déc. / 1er janv., absences neutres, date de gain), BAD-02 (tirage, atteignabilité, moins de 12, remplacement à partir de septembre) |
| `core` `BadgeAnimationTest` | BAD-07 (courbes, clés, paliers, remplissage avant / après, durée) |
| `app` `BadgeRepositoryTest` | BAD-01/03 (gagné, vu, jamais retiré), BAD-04 (galerie), BAD-08 (outils), BAD-03 (export format 3, import avec et sans badges, code inconnu refusé) |
| `app` `TaskFormIncrement10Test` (inc.11) | FORM-02 : texte de l'astuce sur les absences |

## Tests unitaires (incrément 12, éclat)

| Classe | User stories |
|---|---|
| `core` `EclatTest` | ECL-01 (seuils, ne redescend jamais), ECL-02 à ECL-07 (rendu par palier, niveau), ECL-08 (annonce, personnalisations, arrivées à animer), ECL-09/10 (éteint, palier forcé) |
| `app` `increment12.EclatTest` | ECL-01 (palier retenu, remise à zéro), ECL-06/07 (choix pris en compte une fois débloqués), ECL-08 (annonce et animation une seule fois), ECL-09, ECL-10, ECL-05 (écarts de couleur des pastels saturés), sauvegarde format 4 (aller-retour, ancienne sauvegarde, valeurs refusées) |
| `core` `EclatTest` (inc.13) | ECL-11, ECL-12 (choix et animation du fond au palier 5, niveau inchangé, annonce) |
| `core` `CatchUpTest` | RAT-02 (jour de manque, bornes du délai), RAT-01 (seule une manquée), RAT-03 (stats au jour du rattrapage, badges : cumuls oui, journée passée non) |
| `app` `increment13.CatchUpRepositoryTest` | RAT-01 (rattraper, annuler, refus), RAT-02 (jour de manque enregistré, app ouverte plus tard, délai dépassé), RAT-04 (format 6, ancienne sauvegarde) |
| `core` `SlotBadgeTest` | CRE-01 à CRE-05, cas inchangés (jour fixé, retard, manqué, date fixe) |
| `app` `increment13.Increment13Test` | FIN-03 (prénom coupé à 20), ECL-11 (fond par défaut, gardé, appliqué au palier 5), ECL-12 (niveau), sauvegarde format 5 (fond, format 4 sans fond, fond inconnu refusé), CRE-03 (jour de réalisation lu avec l'occurrence) |

## Tests unitaires (0.13.3, sauvegarde Android)

| Test | Couvre |
|---|---|
| `app` `backup.AndroidBackupRulesTest` | K2 : base et réglages sauvegardés, état du rappel et outils de test exclus, mêmes règles Android 12+ (sauvegarde, transfert) et Android 11 et moins, sauvegarde Android activée |

## Tests unitaires (heure d'été, T2)

| Test | Couvre |
|---|---|
| `core` `DaylightSavingTest` | US-38 (journée à 4 h les nuits du 28 mars et du 31 octobre 2027), US-23/US-24 (rappel du matin, réveil le jour du changement, réveil dans l'heure inexistante, heure répétée, rappel rattrapé la nuit), US-39 (moment des statistiques) |

## Tests de propriétés du moteur (T4)

| Test | Couvre |
|---|---|
| `core` `EnginePropertiesTest` | 2 000 cas tirés au hasard (graine fixe) par règle : US-19 (rattrapage de N jours = N passages quotidiens), US-20/US-21/US-22 (idempotence, manquée définitive, décalage flexible seulement, 2 au plus, jamais sur un jour bloqué ni sur l'occurrence suivante, créneau manqué à la bonne date), US-25 (Décaler, Déjà faite), US-03/US-04 (récurrences dans l'ordre, sans chevauchement, même rythme, occurrence suivante) |

## Test de charge (0.13.4, T3)

| Test | Couvre |
|---|---|
| `core` `LoadTest` | 5 ans d'historique (40 tâches, ≈ 10 000 occurrences, absences) : calcul des badges après une coche (plafond 300 ms), 1re évaluation avec tirage et remplacements (plafond 1,5 s), statistiques (plafond 300 ms) ; BAD-01/BAD-02 : le calcul partagé donne les mêmes badges que le calcul badge par badge. Temps mesurés imprimés dans la sortie du test |

## Mise à jour d'APK (0.13.5, T5)

| Test | Couvre |
|---|---|
| CI `update-test` (`.github/scripts/update_test.sh`, émulateur API 34) | Installation d'une nouvelle version par-dessus la dernière Release : même signature (sinon échec), démarrage sans plantage, fichiers de base gardés. Complète `DatabaseSchemaTest` (migrations) ; M80 pour les vraies données |

## Incrément 14, PR 1 (0.14.0, icône et hachures)

| Test | Couvre |
|---|---|
| `Increment7ScenarioTest.hachures_espace_entre_deux_jours_d_absence_en_semaine` | Inc.14 C1 : 4 dp entre deux jours d'absence voisins en vue Semaine (maquette validée le 18 déc.) |
| M81 (manuel) | Inc.14 C1 : nouvelle icône de notification dans la barre d'état |

## Incrément 14, PR 2 (0.14.1, calendriers)

| Test | Couvre |
|---|---|
| `Increment14ScenarioTest.formulaire_tache_glisser_change_de_mois_sans_revenir_avant_le_mois_en_cours` | Inc.14 C2 : glisser change de mois dans le formulaire de tâche, jamais avant le mois en cours |
| `Increment14ScenarioTest.absence_le_calendrier_montre_les_absences_deja_prevues_et_se_glisse` | Inc.14 C2 : calendrier d'absence = grille commune, absences déjà prévues marquées, glisser |
| M82 (manuel) | Inc.14 C2 : rendu (carrés arrondis) et geste réel |

## Incrément 14, PR 3 (0.14.2, dialogue du jour)

| Test | Couvre |
|---|---|
| `Increment14ScenarioTest.dialogue_du_jour_actions_en_colonnes_modifier_au_milieu_faite_a_droite` | Inc.14 C3 : Fixer | Modifier | Faite, « Modifier » aligné, place vide sans « Fixer » ; 0.14.4 : nom long sur toute la largeur, boutons dessous à droite |
| `AheadScenarioTest`, `Increment2ScenarioTest`, `Increment13ScenarioTest`, `PastDateScenarioTest` | US-36, US-08, RAT-01 : mêmes actions, trouvées par leur description |
| M83 (manuel) | Inc.14 C3 : rendu et confort |

## Incrément 14, PR 4 (0.14.3, notifications)

| Test | Couvre |
|---|---|
| `core` `ReminderModeTest` | Inc.14 C4 : Le matin (inchangé), avant le moment habituel (11 h 30 / 13 h 30 / 17 h 30, matin ou inconnu = matin), heure fixe (jamais avant 4 h), décisions ; moment habituel sur 8 semaines, 20 tâches au moins |
| `app` `notify.NotificationSettingsTest` | Inc.14 C4 : valeurs par défaut, réglages gardés, heure avant 4 h refusée, rappel à heure fixe et avant le moment, rappel éteint (jour traité sans notification), décalages éteints, règle du bandeau, phrase du moment |
| `Increment14ScenarioTest.reglages_rappel_du_jour_eteint_grise_quand_puis_moment_habituel` | Inc.14 C4 : bloc au-dessus de Sauvegarde, « Quand ? » grisé quand le rappel est éteint, choix du moment habituel, interrupteur des décalages |
| M84 (manuel) | Inc.14 C4 : vraies alarmes, sélecteur d'heure, permission Android |

## Correctif 0.14.5 (icône de notification)

| Test | Couvre |
|---|---|
| `notify.NotificationIconTest` | Icône de notification : se charge en 24 dp ; contour rond (centre 12,12, rayon 9,5) ; coche évidée, entièrement dans le disque |
| M81 (manuel) | Rendu par le système : rond coché net dans la barre d'état et le volet |

## Lot B, B11 (1.0.0, release signée)

| Test | Couvre |
|---|---|
| `AppIdentityTest`, `AppIdentitySystemTest` | APK debug : nom « Hokori-debug », paquet `com.idoz.taskmanager.debug` |
| CI « Mise à jour par-dessus la dernière Release » | Debug installée par-dessus la Release (ou à côté au changement de paquet) ; APK release signé installé et lancé sans plantage |
| Workflow Release | APK release signé avec la clé secrète, pas avec la clé de debug |
| M85 (manuel) | Passage à la 1.0.0 (export, désinstallation, import), R8 sur téléphone, les deux apps côte à côte |

## Lot B, B12 (1.0.1, raccourcis de l'icône)

| Test | Couvre |
|---|---|
| `ShortcutsSystemTest` | Raccourcis Mes tâches, Nouvelle tâche, Nouvelle absence : déclarés dans cet ordre, vers MainActivity du bon paquet ; chacun ouvre son écran |
| `lotb.ShortcutAbsenceTest` | Nouvelle absence : d'aujourd'hui au dimanche |
| M86 (manuel) | Lanceur réel, raccourci épinglé, app déjà ouverte |

## Finitions (1.1.0, créneaux dans le dialogue du jour, plus de « Bonne absence ! »)

| Test | Couvre |
|---|---|
| `core` `LatePlannerTest` (créneau fait / manqué / à faire) | Fait : dialogue et grille le jour fait seulement, coché en avance sur le 1er jour ; manqué : dernier jour seulement ; à faire : chaque jour ; jour fixé prioritaire |
| `core` `SlotBadgeTest` | Manqué : une seule gommette |
| `app` `Increment13Test` (CRE-03) | Créneau fait : dialogue et grille le jour fait |
| `app` `notify.AbsenceNotificationTest` | 1er jour d'absence : pas de « Bonne absence ! », rappel habituel (hors domicile seulement, rien sinon) |
| M87 (manuel) | Dialogue du jour et grille sur un vrai téléphone ; 1er jour d'absence |

## « Modifier la tâche » en blocs (1.2.0)

| Test | Couvre |
|---|---|
| `EditBlocksScenarioTest.blocs_replies_avec_leur_valeur_un_seul_ouvert` | Tout replié avec les valeurs ; un seul bloc ouvert ; la valeur suit le réglage ; enregistrement |
| `EditBlocksScenarioTest.creneau_pas_de_bloc_si_pas_faite` | Créneau : pas de bloc « Si elle n'est pas faite » ; bloc « Date » ouvre le calendrier |
| `Increment2ScenarioTest`, `PastDateScenarioTest` | Modification d'une tâche en passant par les blocs « Nom » et « Répétition » |
| M88 (manuel) | Rendu, TalkBack, clavier |

## « Modifier la tâche », sauvegarde automatique (1.3.0)

| Test | Couvre |
|---|---|
| `ui.TaskFormViewModelTest` (3 cas 1-3-0) | Enregistrement à chaque changement, nom à la fermeture du clavier ; « Annuler » revient avant une série du même réglage ; nom vide ou sans date : rien d'enregistré |
| `EditBlocksScenarioTest` | Date ferme enregistrée + barre, « Annuler » ; nom vide refusé puis nom enregistré ; plus d'« Enregistrer » |
| `Increment2ScenarioTest`, `PastDateScenarioTest` | Modification sans « Enregistrer » (barre puis Retour) |
| M89 (manuel) | Clavier réel, barre 5 s, Retour système |

## Badges R05 et S12 (1.3.1)

| Test | Couvre |
|---|---|
| `core` `BadgeEngineTest` (R05, S12) | R05 tirable sans date flexible ; S12 sur les dates de bascule des saisons |
| `app` `BadgeRepositoryTest.coche_depuis_un_jour_passe_compte_pour_deja_fait_R05` | Coche d'un jour passé : `already_done`, compte pour R05 ; coche du jour : non |
| M90 (manuel) | Coche depuis un jour passé sur le téléphone |

## F5 tâche saisonnière ou en pause, données (1.4.0)

| Test | Couvre |
|---|---|
| `core` `ActivityTest` | Masque des mois ; occurrences dans la saison seulement ; pause puis reprise selon la répétition ; créneau en cours supprimé ; prolongation ; prochain jour actif |
| `app` `f5.ActivityRepositoryTest` | Création avec saison ; pause en modification (créneau en cours retiré, aucune manquée) et fin de pause ; ponctuelle sans activité ; sauvegarde format 7 et import format 6 |
| `DatabaseSchemaTest.migration_7_8_saison_et_pause_vides` | Migration v7 → v8 |

## F5 tâche saisonnière ou en pause, écrans (1.5.0)

| Test | Couvre |
|---|---|
| `app` `f5.ActivityFormatTest` | Saison en clair (« D'avril à septembre », passage par janvier), bloc, ligne de Mes tâches, estompage |
| `ui.TaskFormViewModelTest` (F5) | Pause enregistrée seulement avec sa date ; saison au toucher des mois ; « Annuler » |
| `EditBlocksScenarioTest.activite_saison_d_avril_a_septembre_puis_mes_taches_estompee` | Bloc Activité, saison, barre, Mes tâches, plus d'occurrence hors saison |
| M91 (manuel) | Sélecteur de date réel, pause, rendu estompé |

## F3 historique d'une tâche (1.6.0)

| Test | Couvre |
|---|---|
| `core` `TaskHistoryTest` | Total, année, 12 mois glissants, hauteur des barres ; ordre des dernières fois, repères « en avance » et « rattrapée » ; moment habituel dès 20 réalisations |
| `app` `f3.TaskHistoryRepositoryTest` | Réalisations de la tâche seulement ; tâche supprimée = pas d'historique |
| `HistoryScenarioTest` | Bouton « Historique » de « Modifier la tâche », total, 12 barres, dernière fois, Retour ; pas de bouton à la création |
| M92 (manuel) | Rendu réel, TalkBack |

## F8 thème sombre (1.7.0)

| Test | Couvre |
|---|---|
| `app` `f8.DarkPaletteTest` | Contrastes des textes et boutons en clair et en sombre ; gommettes et statuts visibles sur le fond sombre ; bande et collines assombries ; réglage « Mode sombre » par défaut et retenu ; au changement de mode, fond avant blocs |
| `DarkThemeScenarioTest` | Réglages › Mode sombre : interrupteur, lien vers le paramètre système, accueil sombre |
| M93 (manuel) | Tous les écrans en sombre, suivi du mode du téléphone |

## Surprise R31 « Jamais trop tard » (1.8.0)

| Test | Couvre |
|---|---|
| `core` `BadgeEngineTest` | R31 : 4 rattrapées = pas encore, 5 = gagné ; compte au jour du rattrapage (série de janvier) ; date du gain ; tiré seulement après un 1er rattrapage ; atteignabilité en septembre ; catalogue de 51 badges |
| `app` `r31.BadgeAssetsTest` | Chaque badge du catalogue a ses images et son animation ; R31 a ses 3 calques |
| M94 (manuel) | Rendu réel du badge et de son animation |

## « Tout est fait pour aujourd'hui » (1.9.0)

| Test | Couvre |
|---|---|
| `core` `DayDoneTest` | Règle : au moins une tâche prévue, toutes faites ; annulée ignorée ; créneau : jour fixé seulement ; créneau restant qui peut attendre, au dernier jour, en retard |
| `app` `ui.HomeViewModelTest` (tout est fait) | Carte après la dernière coche seulement, tâches faites du jour, « Annuler » retire la carte |
| `AllDoneScenarioTest` | Carte et « Faite à 9 h 12 » sur l'accueil ; créneau en cours proposé dessous |
| M95 (manuel) | Rendu réel, clair et sombre |

## Étincelles à la coche (éclat, palier 7) (1.10.0)

| Test | Couvre |
|---|---|
| `core` `EclatTest` | Seuil 25, « Éclat 5 », pas d'étincelles avant |
| `EclatPaliersScenarioTest` (palier 7) | Coche normale et aucune étincelle, animations coupées |
| M96 (manuel) | Rendu réel, clair et sombre |

## Écran Détail (éclat, palier 7) (1.11.0)

| Test | Couvre |
|---|---|
| `core` `DetailTest` | Périodes, totaux, tri, absences, heures, catégories (règle « surtout le … ») |
| `app` `DetailRepositoryTest` | Faite, manquée, rattrapée ; à faire ignorée |
| `EclatPaliersScenarioTest` (Détail) | Ouverture depuis Statistiques, mois, année, semaine ; pas de lien au palier 6 |
| M97 (manuel) | Rendu réel, clair et sombre |

## Animation de fin de journée (éclat, palier 8) (1.12.0)

| Test | Couvre |
|---|---|
| `core` `EclatTest` (palier 8) | Seuil 30, annonce du choix, niveau inchangé |
| `app` `EclatTest` (sauvegarde) | Choix exporté puis réimporté |
| `EclatPaliersScenarioTest` (palier 8) | Une fois par jour, autre choix rejouable, pas de choix au palier 7 |
| M98 (manuel) | Rendu réel des trois animations, clair et sombre |

## Éclat, paliers 9 à 12 (1.13.0)

| Test | Couvre |
|---|---|
| `core` `EclatTest` (paliers 9 à 12) | Seuils 35, 40, 45 et 51, niveaux 6 à 8, forme des étincelles |
| `app` `DarkPaletteTest` (palier 10) | Contrastes en clair et en sombre, teinte de la maquette |
| `app` `EclatTest` (sauvegarde) | Étincelles exportées puis réimportées |
| `EclatPaliersScenarioTest` (paliers 10 et 12) | Choix des étincelles dans Réglages, coche normale |
| M99 (manuel) | Rendu réel, clair et sombre |

## Éclat, paliers 14 et 15 (1.14.0)

| Test | Couvre |
|---|---|
| `core` `EclatTest` (paliers 13 à 15) | Seuils 57, 63 et 68, silence au palier 13, niveaux 9 et 10, texte final |
| `EclatPaliersScenarioTest` (paliers 14 et 15) | Dégradé en semaine et en mois, décor des autres écrans, formulaire compris depuis la 1.14.1 |
| M100 (manuel) | Rendu réel, clair et sombre |

## Retours de test (tâches, mode sombre) (1.14.1)

| Test | Couvre |
|---|---|
| `EditBlocksScenarioTest` | Même ordre qu'à la création : Nom, Catégorie, Date, Répétition |
| `DarkThemeScenarioTest` | Interrupteur du mode sombre, retour au paramètre système, accueil sombre |
| `app` `f8.DarkPaletteTest` (changement de mode) | Le fond change avant les blocs, dans les deux sens |
| `EclatPaliersScenarioTest` (paliers 7 et 8, animations actives) | Tâche cochée en fin de glissement, « Annuler » ; fin de journée rejouée le lendemain (app ouverte, puis relancée) et après une popin tardive |
| `DebugToolsSystemTest` | « +1 jour » : la fin de journée peut être rejouée |
| M101 (manuel) | Rendu réel, fluidité du changement de mode |

## Retours de test sur l'éclat (1.14.2)

| Test | Couvre |
|---|---|
| `FinaleAfterDebugDayTest` | Palier 8 : fin de journée à chaque « +1 jour » des Outils de test |
| `EclatPaliersScenarioTest` (palier 15) | Formulaire décoré |
| M102 (manuel) | Rendu réel, clair et sombre |

## Coche, soleil et vagues (1.15.0)

| Test | Couvre |
|---|---|
| `EclatPaliersScenarioTest` (palier 7) | Coche au bout du glissement, squelette, « Annuler » pendant les étincelles |
| `EclatPaliersScenarioTest` (palier 8) | Soleil et vagues joués jusqu'au bout |
| `LeavingRowTest` | La tâche cochée garde sa place, une seule fois |
| `DarkPaletteTest` | Vagues aux 8 couleurs de l'en-tête, textes lisibles |

## L'en-tête défile avec le contenu (1.15.1)

| Test | Couvre |
|---|---|
| `EclatPaliersScenarioTest` (défilement) | Bande de l'accueil et du palier 15 qui défilent, fond du bas fixe |

## Le même en-tête sur tous les écrans (1.15.2)

| Test | Couvre |
|---|---|
| `ScreenHeaderScenarioTest` | « Retour », titre et contenu à la même hauteur sur 11 écrans (paliers 6 et 15), couleur entre titre et contenu, Catégories qui défile |
| `ScreenHeaderFontTest` | La couleur grandit avec les très grands caractères |
| `TitleSizeTest` | Titre qui rapetisse à côté d'un lien sur un téléphone étroit |

## L'absence a sa page (1.16.0)

| Test | Couvre |
|---|---|
| `AbsencesViewModelTest` (`modifier - …`) | Nom et dates enregistrés seuls, « Annuler », « Retour » avec un changement en attente, conflits au départ |
| `Increment7ScenarioTest.absence_…` | Question avant de perdre une saisie, modification annulable, clavier fermé à l'ouverture (remplace la liste repliée de l'US-42) |
| `Increment5ScenarioTest`, `Increment6ScenarioTest`, `Increment14ScenarioTest`, `ShortcutsSystemTest` | Parcours adaptés : calendrier dans la page, bouton + et raccourci |
| `ScreenHeaderScenarioTest` | « Nouvelle absence » et « Modifier l'absence » ont le même en-tête que les autres écrans |

## La catégorie a sa page (1.17.0)

| Test | Couvre |
|---|---|
| `CategoryViewModelTest` (`modifier - …`, `creation, …`) | Forme et nom enregistrés seuls, « Annuler », nom refusé, « Retour » avec un nom en attente |
| `CategoryRepositoryTest` (`essayer des formes…`) | Les gommettes d'origine reviennent avec la forme d'origine |
| `Increment8ScenarioTest` | Parcours adaptés : page au lieu de la fenêtre, saisie de la tâche gardée, clavier fermé (remplace le curseur automatique de la 0.8.1) |
| `TaskFormViewModelTest` (`saison ou pause retiree…`) | Un créneau garde ses périodes quand sa saison ou sa pause est retirée |

## Passe d'ergonomie (1.18.0)

| Test | Couvre |
|---|---|
| `EditBlocksScenarioTest.toucher_une_tache_du_jour_ouvre_modifier` | Toucher une tâche du jour |
| `EditBlocksScenarioTest.nouvelle_tache_retour_demande_avant_de_perdre_la_saisie` | Question au « Retour » d'une création |
| `EditBlocksScenarioTest.pause_calendrier_dans_la_page` | Date de reprise sur le calendrier du bloc |
| `Increment13ScenarioTest.prenom_20_caracteres_enregistre_a_la_frappe` | Prénom sans bouton (remplace le bouton disquette de FIN-03) |
