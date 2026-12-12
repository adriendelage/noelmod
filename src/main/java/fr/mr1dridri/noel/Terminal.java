package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.text.Normalizer;
import java.util.*;

/**
 * Terminal de la salle des coffres (coffre de dépôt de l'étage) : liste de tout ce qui est stocké,
 * recherche (en français ou en anglais), filtres par famille, retrait en un clic et dépôt direct.
 * Interface 100 % vanilla : un coffre double « virtuel » dont le serveur intercepte les clics.
 */
public final class Terminal {
    private Terminal() {}

    private static final String[] CATEGORIES = {"Tout", "Blocs", "Minerais", "Nourriture", "Équipement", "Divers"};
    private static final Item[] ICONES_CAT = {Items.CHEST, Items.BRICKS, Items.DIAMOND, Items.BREAD, Items.IRON_SWORD, Items.FEATHER};

    private static final class Session {
        Maisons.Maison maison;
        BlockPos depot;
        String filtre = "";
        int categorie, page;
        boolean parNom;
        List<Ligne> lignes = List.of();
        long totalObjets;
        int coffresPleins, coffresTotal;
    }

    private record Ligne(ItemStack modele, long total) {}

    private static final Map<UUID, Session> sessions = new HashMap<>();
    private static final Set<UUID> attenteRecherche = new HashSet<>();

    // ------------------------------------------------------------------ ouverture

    public static void ouvrir(ServerPlayer p, Maisons.Maison m, BlockPos depot) {
        Session s = sessions.computeIfAbsent(p.getUUID(), k -> new Session());
        if (s.maison != m) { s.filtre = ""; s.categorie = 0; s.page = 0; }
        s.maison = m;
        s.depot = depot;
        rouvrir(p, s);
    }

    private static void rouvrir(ServerPlayer p, Session s) {
        SimpleContainer vue = new SimpleContainer(54);
        MenuProvider mp = new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, vue, s, (ServerPlayer) pl),
                Component.literal("§8📦 Salle des coffres" + (s.filtre.isEmpty() ? "" : " §7— « " + s.filtre + " »")));
        p.openMenu(mp);
    }

    // ------------------------------------------------------------------ inventaire agrégé

    private static void calculer(ServerPlayer p, Session s) {
        ServerLevel level = (ServerLevel) p.level();
        Maisons.relire(level, s.maison);
        List<Ligne> tout = new ArrayList<>();
        long total = 0;
        int pleins = 0;
        for (BlockPos c : s.maison.coffres) {
            Container cont = level.getBlockEntity(c) instanceof Container cc ? cc : null;
            if (cont == null) continue;
            boolean plein = true;
            for (int i = 0; i < cont.getContainerSize(); i++) {
                ItemStack st = cont.getItem(i);
                if (st.isEmpty()) { plein = false; continue; }
                total += st.getCount();
                boolean fusion = false;
                for (int k = 0; k < tout.size(); k++) {
                    if (ItemStack.isSameItemSameComponents(tout.get(k).modele(), st)) {
                        tout.set(k, new Ligne(tout.get(k).modele(), tout.get(k).total() + st.getCount()));
                        fusion = true;
                        break;
                    }
                }
                if (!fusion) tout.add(new Ligne(st.copyWithCount(1), st.getCount()));
            }
            if (plein) pleins++;
        }
        List<String[]> requete = requete(s.filtre);
        List<Ligne> res = new ArrayList<>();
        for (Ligne l : tout) if (categorie(l.modele()) >= 0 && (s.categorie == 0 || categorie(l.modele()) == s.categorie) && correspond(l.modele(), requete)) res.add(l);
        if (s.parNom) res.sort(Comparator.comparing(l -> l.modele().getHoverName().getString()));
        else res.sort(Comparator.comparingLong(Ligne::total).reversed());
        s.lignes = res;
        s.totalObjets = total;
        s.coffresPleins = pleins;
        s.coffresTotal = s.maison.coffres.size();
        int pages = Math.max(1, (res.size() + 44) / 45);
        s.page = Math.max(0, Math.min(s.page, pages - 1));
    }

    private static int categorie(ItemStack st) {
        if (st.has(DataComponents.MAX_DAMAGE)) return 4;
        if (st.has(DataComponents.FOOD)) return 3;
        String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
        if (id.startsWith("raw_") || id.endsWith("_ingot") || id.endsWith("_nugget") || id.endsWith("_ore")
                || id.matches("(diamond|emerald|lapis_lazuli|redstone|coal|charcoal|quartz|amethyst_shard|netherite_scrap|flint|glowstone_dust)"))
            return 2;
        if (st.getItem() instanceof BlockItem) return 1;
        return 5;
    }

    private static void remplir(SimpleContainer vue, Session s) {
        vue.clearContent();
        int debut = s.page * 45;
        for (int i = 0; i < 45 && debut + i < s.lignes.size(); i++) {
            Ligne l = s.lignes.get(debut + i);
            ItemStack aff = l.modele().copyWithCount((int) Math.max(1, Math.min(l.modele().getMaxStackSize(), l.total())));
            List<Component> lore = new ArrayList<>();
            for (String t : new String[]{"§7En stock : §f" + format(l.total()), "§eClic gauche §7: prendre une pile",
                    "§eClic droit §7: prendre 1", "§eMaj + clic §7: remplir l'inventaire"})
                lore.add(Component.literal(t).withStyle(x -> x.withItalic(false)));
            aff.set(DataComponents.LORE, new ItemLore(lore));
            vue.setItem(i, aff);
        }
        int pages = Math.max(1, (s.lignes.size() + 44) / 45);
        vue.setItem(45, bouton(Items.ARROW, s.page > 0 ? "§e◀ Page précédente" : "§8◀ Page précédente", "§7Page " + (s.page + 1) + " / " + pages));
        vue.setItem(46, bouton(Items.SPYGLASS, "§a🔍 Rechercher", "§7Tape ensuite le nom dans le chat", "§7(français ou anglais : diamant, fer, bûche…)"));
        if (!s.filtre.isEmpty()) vue.setItem(47, bouton(Items.BARRIER, "§c✖ Effacer la recherche", "§7Recherche : §f" + s.filtre));
        List<String> cats = new ArrayList<>();
        for (int i = 0; i < CATEGORIES.length; i++) cats.add((i == s.categorie ? "§a▶ " : "§7  ") + CATEGORIES[i]);
        cats.add("§eClic : famille suivante, clic droit : précédente");
        vue.setItem(48, bouton(ICONES_CAT[s.categorie], "§6Famille : §f" + CATEGORIES[s.categorie], cats.toArray(new String[0])));
        vue.setItem(49, bouton(Items.BOOK, "§6Salle des coffres",
                "§7Objets stockés : §f" + format(s.totalObjets),
                "§7Types différents : §f" + s.lignes.size() + (s.filtre.isEmpty() && s.categorie == 0 ? "" : " §8(filtrés)"),
                "§7Coffres pleins : §f" + s.coffresPleins + " / " + s.coffresTotal,
                "",
                "§8Dépôt : Maj + clic sur un objet de ton inventaire,",
                "§8ou pose un objet tenu dans la liste."));
        vue.setItem(50, bouton(Items.CHEST, "§e📦 Ouvrir le coffre de dépôt", "§7Le coffre normal : ce que tu y mets", "§7part trier tout seul."));
        vue.setItem(51, bouton(s.parNom ? Items.NAME_TAG : Items.HOPPER, "§6Tri : §f" + (s.parNom ? "par nom" : "par quantité"), "§eClic pour changer"));
        vue.setItem(53, bouton(Items.ARROW, s.page < pages - 1 ? "§ePage suivante ▶" : "§8Page suivante ▶", "§7Page " + (s.page + 1) + " / " + pages));
        for (int i : new int[]{52}) vue.setItem(i, bouton(Items.STAINED_GLASS_PANE.gray(), " "));
        if (s.filtre.isEmpty()) vue.setItem(47, bouton(Items.STAINED_GLASS_PANE.gray(), " "));
    }

    private static ItemStack bouton(Item it, String nom, String... lignes) {
        ItemStack st = new ItemStack(it);
        st.set(DataComponents.CUSTOM_NAME, Component.literal(nom).withStyle(x -> x.withItalic(false)));
        if (lignes.length > 0) {
            List<Component> lore = new ArrayList<>();
            for (String l : lignes) lore.add(Component.literal(l).withStyle(x -> x.withItalic(false)));
            st.set(DataComponents.LORE, new ItemLore(lore));
        }
        return st;
    }

    private static String format(long n) {
        return String.format(Locale.FRANCE, "%,d", n).replace(' ', ' ').replace(' ', ' ');
    }

    // ------------------------------------------------------------------ retrait / dépôt

    /** Retire jusqu'à n objets identiques au modèle des coffres et les donne au joueur. Renvoie le nombre donné. */
    private static int retirer(ServerPlayer p, Session s, ItemStack modele, int n) {
        ServerLevel level = (ServerLevel) p.level();
        Inventory inv = p.getInventory();
        int donnes = 0;
        for (BlockPos c : s.maison.coffres) {
            if (donnes >= n) break;
            if (!(level.getBlockEntity(c) instanceof Container cont)) continue;
            for (int i = 0; i < cont.getContainerSize() && donnes < n; i++) {
                ItemStack st = cont.getItem(i);
                if (st.isEmpty() || !ItemStack.isSameItemSameComponents(st, modele)) continue;
                int prendre = Math.min(st.getCount(), n - donnes);
                ItemStack pris = st.copyWithCount(prendre);
                inv.add(pris);                       // ce qui ne rentre pas reste dans « pris »
                int effectifs = prendre - pris.getCount();
                if (effectifs <= 0) return donnes;   // inventaire plein
                st.shrink(effectifs);
                cont.setItem(i, st.isEmpty() ? ItemStack.EMPTY : st);
                cont.setChanged();
                donnes += effectifs;
                if (!pris.isEmpty()) return donnes;
            }
        }
        return donnes;
    }

    private static int placeLibre(Inventory inv, ItemStack modele) {
        int place = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) place += modele.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(st, modele)) place += Math.max(0, st.getMaxStackSize() - st.getCount());
        }
        return place;
    }

    // ------------------------------------------------------------------ menu

    private static final class Menu extends ChestMenu {
        private final SimpleContainer vue;
        private final Session s;
        private final ServerPlayer joueur;

        Menu(int id, Inventory inv, SimpleContainer vue, Session s, ServerPlayer joueur) {
            super(MenuType.GENERIC_9x6, id, inv, vue, 6);
            this.vue = vue;
            this.s = s;
            this.joueur = joueur;
            actualiser();
        }

        void actualiser() {
            calculer(joueur, s);
            remplir(vue, s);
            broadcastChanges();
        }

        @Override
        public void clicked(int slot, int bouton, ContainerInput type, Player pl) {
            if (type == ContainerInput.PICKUP_ALL || type == ContainerInput.QUICK_CRAFT || type == ContainerInput.CLONE) {
                broadcastFullState();
                return;
            }
            // clic dans l'inventaire du joueur
            if (slot >= 54 || slot < 0) {
                if (type == ContainerInput.QUICK_MOVE && slot >= 54) {
                    var sl = slots.get(slot);
                    ItemStack st = sl.getItem();
                    if (!st.isEmpty()) {
                        int avant = st.getCount();
                        ItemStack reste = Maisons.ranger((ServerLevel) joueur.level(), s.maison, st.copy());
                        sl.set(reste);
                        if (reste.getCount() < avant) Fx.sonJoueur(joueur, SoundEvents.ITEM_PICKUP, 0.4f, 1.4f);
                        else Fx.actionBar(joueur, "§cLa salle des coffres est pleine pour cet objet.");
                        actualiser();
                    }
                    return;
                }
                super.clicked(slot, bouton, type, pl);
                return;
            }
            // objet tenu au curseur posé dans la liste = dépôt
            if (!getCarried().isEmpty()) {
                ItemStack reste = Maisons.ranger((ServerLevel) joueur.level(), s.maison, getCarried().copy());
                setCarried(reste);
                Fx.sonJoueur(joueur, SoundEvents.ITEM_PICKUP, 0.4f, 1.4f);
                actualiser();
                return;
            }
            if (type != ContainerInput.PICKUP && type != ContainerInput.QUICK_MOVE) { broadcastFullState(); return; }

            if (slot < 45) {
                int idx = s.page * 45 + slot;
                if (idx >= s.lignes.size()) return;
                ItemStack modele = s.lignes.get(idx).modele();
                int n;
                if (type == ContainerInput.QUICK_MOVE) n = placeLibre(joueur.getInventory(), modele);
                else n = bouton == 1 ? 1 : modele.getMaxStackSize();
                int donnes = retirer(joueur, s, modele, n);
                if (donnes > 0) Fx.sonJoueur(joueur, SoundEvents.ITEM_PICKUP, 0.5f, 1f);
                else Fx.actionBar(joueur, "§cTon inventaire est plein.");
                actualiser();
                return;
            }
            switch (slot) {
                case 45 -> { if (s.page > 0) { s.page--; actualiser(); } }
                case 53 -> { s.page++; actualiser(); }
                case 46 -> {
                    attenteRecherche.add(joueur.getUUID());
                    joueur.closeContainer();
                    Fx.msg(joueur, "§a🔍 Tape dans le chat ce que tu cherches §7(ex. diamant, fer, bûche, pioche…). §8« annuler » pour revenir.");
                }
                case 47 -> { if (!s.filtre.isEmpty()) { s.filtre = ""; s.page = 0; rouvrir(joueur, s); } }
                case 48 -> {
                    s.categorie = Math.floorMod(s.categorie + (bouton == 1 ? -1 : 1), CATEGORIES.length);
                    s.page = 0;
                    actualiser();
                }
                case 50 -> {
                    if (joueur.level().getBlockEntity(s.depot) instanceof MenuProvider coffre) joueur.openMenu(coffre);
                }
                case 51 -> { s.parNom = !s.parNom; actualiser(); }
                default -> {}
            }
            Fx.sonJoueur(joueur, SoundEvents.UI_BUTTON_CLICK.value(), 0.3f, 1.2f);
        }

        @Override
        public ItemStack quickMoveStack(Player p, int i) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player p) {
            return p.distanceToSqr(s.depot.getX() + 0.5, s.depot.getY() + 0.5, s.depot.getZ() + 0.5) < 64;
        }

        @Override
        public void removed(Player p) {
            vue.clearContent(); // l'affichage n'est jamais rendu au joueur
            super.removed(p);
        }
    }

    /** Test : menu du terminal pour un joueur (même factice), avec un filtre. */
    static net.minecraft.world.inventory.AbstractContainerMenu testMenu(ServerPlayer p, Maisons.Maison m, BlockPos depot, String filtre) {
        Session s = new Session();
        s.maison = m;
        s.depot = depot;
        s.filtre = filtre;
        return new Menu(0, p.getInventory(), new SimpleContainer(54), s, p);
    }

    // ------------------------------------------------------------------ recherche par le chat

    /** @return false si le message est une recherche (il n'est alors pas diffusé). */
    public static boolean chat(PlayerChatMessage msg, ServerPlayer p) {
        if (!attenteRecherche.remove(p.getUUID())) return true;
        Session s = sessions.get(p.getUUID());
        if (s == null || s.maison == null) return true;
        String t = msg.signedContent().trim();
        if (!t.equalsIgnoreCase("annuler")) {
            s.filtre = t.length() > 40 ? t.substring(0, 40) : t;
            s.page = 0;
        }
        if (p.distanceToSqr(s.depot.getX() + 0.5, s.depot.getY() + 0.5, s.depot.getZ() + 0.5) < 64) rouvrir(p, s);
        else Fx.msg(p, "§7Tu t'es éloigné du terminal.");
        return false;
    }

    public static void deconnexion(ServerPlayer p) {
        sessions.remove(p.getUUID());
        attenteRecherche.remove(p.getUUID());
    }

    private static String norm(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
    }

    /** Mots français courants → termes anglais (le serveur ne connaît que les noms anglais des objets). */
    private static final Map<String, String> FR = new HashMap<>();
    static {
        String[] paires = {
                "diamant", "diamond", "fer", "iron", "or", "gold", "cuivre", "copper", "charbon", "coal", "emeraude", "emerald",
                "lapis", "lapis", "netherite", "netherite", "quartz", "quartz", "amethyste", "amethyst", "silex", "flint",
                "bois", "log|planks|wood", "buche", "log", "planche", "planks", "baton", "stick", "pierre", "stone", "roche", "stone",
                "galet", "cobblestone", "gravier", "gravel", "sable", "sand", "terre", "dirt", "argile", "clay", "verre", "glass",
                "laine", "wool", "ble", "wheat", "graine", "seeds", "graines", "seeds", "carotte", "carrot", "patate", "potato",
                "betterave", "beetroot", "canne", "sugar_cane", "citrouille", "pumpkin", "pasteque", "melon", "oeuf", "egg",
                "cuir", "leather", "plume", "feather", "os", "bone", "fil", "string", "ficelle", "string", "poudre", "gunpowder|powder|dust",
                "fleche", "arrow", "arc", "bow", "arbalete", "crossbow", "epee", "sword", "pioche", "pickaxe", "hache", "axe",
                "pelle", "shovel", "houe", "hoe", "casque", "helmet", "plastron", "chestplate", "jambieres", "leggings",
                "bottes", "boots", "bouclier", "shield", "pomme", "apple", "pain", "bread", "boeuf", "beef", "steak", "beef",
                "viande", "beef|porkchop|chicken|mutton|rabbit", "porc", "porkchop", "poulet", "chicken", "mouton", "mutton",
                "lapin", "rabbit", "poisson", "cod|salmon|fish", "saumon", "salmon", "morue", "cod", "torche", "torch",
                "lanterne", "lantern", "coffre", "chest", "lit", "bed", "livre", "book", "papier", "paper", "sucre", "sugar",
                "perle", "pearl", "chair", "flesh", "araignee", "spider", "oeil", "eye", "minerai", "ore", "brut", "raw",
                "lingot", "ingot", "pepite", "nugget", "bloc", "block", "escalier", "stairs", "dalle", "slab", "mur", "wall",
                "barriere", "fence", "porte", "door", "trappe", "trapdoor", "feuille", "leaves", "feuilles", "leaves",
                "pousse", "sapling", "fleur", "flower|tulip|poppy|dandelion|orchid|allium|daisy|cornflower", "champignon", "mushroom",
                "glace", "ice", "neige", "snow", "boule", "ball", "seau", "bucket", "eau", "water", "lave", "lava", "lait", "milk",
                "fiole", "bottle", "potion", "potion", "obsidienne", "obsidian", "tuf", "tuff", "ardoise", "deepslate",
                "chene", "oak", "bouleau", "birch", "sapin", "spruce", "epicea", "spruce", "acacia", "acacia", "cerisier", "cherry",
                "bambou", "bamboo", "cactus", "cactus", "selle", "saddle", "laisse", "lead", "boussole", "compass", "horloge", "clock",
                "carte", "map", "canne a peche", "fishing_rod", "brique", "brick", "trempe", "hopper", "entonnoir", "hopper",
                "piston", "piston", "rail", "rail", "slime", "slime", "ender", "ender", "farine", "bone_meal", "cristal", "crystal",
                "corde", "string", "plumes", "feather", "lingots", "ingot", "diamants", "diamond", "pommes", "apple",
        };
        for (int i = 0; i + 1 < paires.length; i += 2) FR.put(paires[i], paires[i + 1]);
    }

    /** Chaque mot de la recherche devient un groupe d'alternatives (le mot lui-même + sa traduction). */
    private static List<String[]> requete(String filtre) {
        List<String[]> r = new ArrayList<>();
        String f = norm(filtre);
        if (f.isEmpty()) return r;
        String trad = FR.get(f);
        if (trad != null) { r.add((f + "|" + trad).split("\\|")); return r; }
        for (String mot : f.split("[\\s_'-]+")) {
            if (mot.length() < 2 && !mot.equals("or")) continue;
            if (mot.equals("de") || mot.equals("du") || mot.equals("des") || mot.equals("la") || mot.equals("le") || mot.equals("en")) continue;
            String tr = FR.get(mot);
            if (tr == null && mot.endsWith("s")) tr = FR.get(mot.substring(0, mot.length() - 1));
            r.add(((tr == null ? mot : mot + "|" + tr)).split("\\|"));
        }
        return r;
    }

    private static boolean correspond(ItemStack st, List<String[]> requete) {
        if (requete.isEmpty()) return true;
        String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
        String nom = norm(st.getHoverName().getString());
        String cible = id + " " + nom.replace(' ', '_');
        for (String[] alternatives : requete) {
            boolean ok = false;
            for (String a : alternatives) {
                if (a.equals("or")) { if (id.contains("gold")) { ok = true; break; } continue; }
                if (cible.contains(a)) { ok = true; break; }
            }
            if (!ok) return false;
        }
        return true;
    }
}
