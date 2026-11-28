package rebirth.tech.client;

/** Branche le bouton "Arbre de recherche" de l'appli Usine du telephone REBIRTH+. */
final class PlusClientHook {
    private PlusClientHook() {}

    static void install() { rebirth.plus.client.ClientHooks.OPEN_TREE = ClientResearch::openTree; }
}
