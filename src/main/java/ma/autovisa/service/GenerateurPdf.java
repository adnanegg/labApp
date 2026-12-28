package ma.autovisa.service;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import ma.autovisa.domaine.DocumentImprimable;
import ma.autovisa.domaine.DocumentImprimable.Champ;
import ma.autovisa.domaine.Imprimable;
import ma.autovisa.domaine.ReglesCentre;
import ma.autovisa.erreur.PanneTechniqueException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Met en page n'importe quel {@link Imprimable} en PDF A4, sans savoir de quel document il s'agit. */
public class GenerateurPdf {
    private static final float MARGE = 50, INTERLIGNE = 17, LARGEUR = PDRectangle.A4.getWidth() - 2 * MARGE;
    private static final Color ENCRE = new Color(0x1B2A33), BLEU = new Color(0x0F5C7A), GRIS = new Color(0x5E6E78), TRAIT = new Color(0xD5DDE2);
    private final Path repertoire;

    public GenerateurPdf(Path repertoire) { this.repertoire = repertoire; }

    public Path generer(Imprimable imprimable) {
        try (PDDocument pdf = new PDDocument()) {
            new Page(pdf).dessiner(imprimable.versDocument());
            Files.createDirectories(repertoire);
            Path fichier = repertoire.resolve(imprimable.nomFichier() + ".pdf");
            pdf.save(fichier.toFile());
            return fichier;
        } catch (IOException e) {
            throw new PanneTechniqueException("Le document n'a pas pu être produit. Fermez-le s'il est déjà ouvert, puis réessayez.", e);
        }
    }

    private static final class Page {
        private final PDDocument pdf;
        private final PDFont normal;
        private final PDFont gras;
        private PDPageContentStream flux;
        private float y;

        Page(PDDocument pdf) throws IOException {
            this.pdf = pdf;
            this.normal = police("DejaVuSans.ttf");
            this.gras = police("DejaVuSans-Bold.ttf");
        }

        private PDFont police(String nom) throws IOException {
            try (InputStream in = GenerateurPdf.class.getResourceAsStream("/polices/" + nom)) { return PDType0Font.load(pdf, in); }
        }

        void dessiner(DocumentImprimable d) throws IOException {
            nouvellePage();
            try {
                texte(gras, 15, BLEU, MARGE, "AUTO-VISA");
                String agrement = "Centre agréé n° " + ReglesCentre.NUMERO_AGREMENT;
                texte(normal, 8, GRIS, MARGE + LARGEUR - largeur(normal, 8, agrement), agrement);
                y -= 12;
                trait();
                y -= 32;
                texte(gras, 17, ENCRE, MARGE, d.titre());
                y -= 18;
                texte(normal, 10, GRIS, MARGE, d.reference());
                y -= 28;
                for (Champ c : d.entete()) champ(c, false);
                y -= 12;
                tableau(d);
                y -= 14;
                for (Champ c : d.pied()) champ(c, true);
            } finally {
                flux.close();
            }
        }

        private void nouvellePage() throws IOException {
            if (flux != null) flux.close();
            PDPage page = new PDPage(PDRectangle.A4);
            pdf.addPage(page);
            flux = new PDPageContentStream(pdf, page);
            y = PDRectangle.A4.getHeight() - 60;
        }

        private void champ(Champ c, boolean accentue) throws IOException {
            texte(normal, 9, GRIS, MARGE, c.libelle());
            for (String ligne : couper(accentue ? gras : normal, 10, c.valeur(), LARGEUR - 150)) {
                texte(accentue ? gras : normal, 10, ENCRE, MARGE + 150, ligne);
                avancer(INTERLIGNE);
            }
        }

        private void tableau(DocumentImprimable d) throws IOException {
            float[] x = positions(d.colonnes().size());
            entetes(d, x);
            for (List<String> ligne : d.lignes()) {
                List<List<String>> cellules = new ArrayList<>();
                int hauteur = 1;
                for (int i = 0; i < ligne.size(); i++) {
                    List<String> morceaux = couper(normal, 9, ligne.get(i), x[i + 1] - x[i] - 8);
                    cellules.add(morceaux);
                    hauteur = Math.max(hauteur, morceaux.size());
                }
                if (y - hauteur * 12 < 70) { nouvellePage(); entetes(d, x); }
                float haut = y;
                for (int i = 0; i < cellules.size(); i++) {
                    y = haut;
                    for (String morceau : cellules.get(i)) { texte(normal, 9, ENCRE, x[i], morceau); y -= 12; }
                }
                y = haut - (hauteur - 1) * 12 - 6;
                trait();
                y -= 14;
            }
        }

        private void entetes(DocumentImprimable d, float[] x) throws IOException {
            for (int i = 0; i < d.colonnes().size(); i++) texte(gras, 9, BLEU, x[i], d.colonnes().get(i));
            y -= 6;
            trait();
            y -= 14;
        }

        /** Première colonne deux fois plus large quand il y en a peu ; répartition égale sinon. */
        private static float[] positions(int n) {
            float[] x = new float[n + 1];
            float part = LARGEUR / (n + (n <= 3 ? 1 : 0.4f));
            x[0] = MARGE;
            for (int i = 1; i <= n; i++) x[i] = x[i - 1] + (i == 1 ? part * (n <= 3 ? 2 : 1.4f) : part);
            return x;
        }

        private void avancer(float pas) throws IOException { y -= pas; if (y < 60) nouvellePage(); }

        private void trait() throws IOException {
            flux.setStrokingColor(TRAIT);
            flux.moveTo(MARGE, y);
            flux.lineTo(MARGE + LARGEUR, y);
            flux.stroke();
        }

        private void texte(PDFont police, float taille, Color couleur, float x, String s) throws IOException {
            flux.beginText();
            flux.setNonStrokingColor(couleur);
            flux.setFont(police, taille);
            flux.newLineAtOffset(x, y);
            flux.showText(imprimable(police, s));
            flux.endText();
        }

        private static List<String> couper(PDFont police, float taille, String s, float maximum) throws IOException {
            List<String> lignes = new ArrayList<>();
            StringBuilder courante = new StringBuilder();
            for (String mot : s.split("\\s+")) {
                String essai = courante.isEmpty() ? mot : courante + " " + mot;
                if (!courante.isEmpty() && largeur(police, taille, essai) > maximum) {
                    lignes.add(courante.toString());
                    courante = new StringBuilder(mot);
                } else {
                    courante = new StringBuilder(essai);
                }
            }
            lignes.add(courante.toString());
            return lignes;
        }

        private static float largeur(PDFont police, float taille, String s) throws IOException {
            return police.getStringWidth(imprimable(police, s)) / 1000 * taille;
        }

        /** Remplace les caractères absents de la police : un nom exotique ne doit pas empêcher d'imprimer. */
        private static String imprimable(PDFont police, String s) {
            StringBuilder sortie = new StringBuilder();
            s.codePoints().forEach(c -> {
                String caractere = new String(Character.toChars(c));
                try {
                    police.encode(caractere);
                    sortie.append(caractere);
                } catch (IOException | IllegalArgumentException absent) {
                    sortie.append('?');
                }
            });
            return sortie.toString();
        }
    }
}
