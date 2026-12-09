package emu.grasscutter.game.gacha;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

final class ChronicleSelectorFilterTest {
    private static boolean excluded(int itemId) throws Exception {
        var banner = new GachaBanner();
        var method = GachaBanner.class.getDeclaredMethod("isExcludedEpitomizedItem", int.class);
        method.setAccessible(true);
        return (boolean) method.invoke(banner, itemId);
    }

    @Test
    void noArtCharactersAreHiddenFromTheSelector() throws Exception {
        assertTrue(excluded(4140)); // Vodyanitsa: playable, but no gacha panel art
        assertTrue(excluded(4143)); // Vesna: playable, but no gacha panel art
    }

    @Test
    void nonExistentIdsStayHidden() throws Exception {
        assertTrue(excluded(1005));
        assertTrue(excluded(1007));
        assertTrue(excluded(20001));
    }

    @Test
    void realFeaturedItemsStayVisible() throws Exception {
        assertFalse(excluded(4150)); // Odette: has GachaShowPanel_A301
        assertFalse(excluded(4133)); // Sandrone: has GachaShowPanel_A295
        assertFalse(excluded(11517)); // weapon wish item
    }
}
