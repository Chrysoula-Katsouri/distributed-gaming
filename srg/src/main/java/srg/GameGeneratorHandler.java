package srg;

/**
 * @deprecated Αντικαταστάθηκε από {@link SRGConnectionHandler}.
 *
 * Στην παλιά υλοποίηση ο Worker έστελνε secret κατά το connect.
 * Τώρα ο Master στέλνει SRG_ADD_GAME, και ο Worker μόνο gameName.
 */
@Deprecated
public class GameGeneratorHandler {
    // Deprecated — see SRGConnectionHandler
}