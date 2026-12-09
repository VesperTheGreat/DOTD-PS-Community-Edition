package emu.grasscutter.game.drop;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.dungeons.enums.DungeonSubType;
import org.junit.jupiter.api.Test;

class DomainMonsterMaterialPolicyTest {
    @Test
    void farmingDomainsAllowRegularEnemyMaterials() {
        assertTrue(InvestigationMonsterDropHelper.allowsDomainMaterials(
                DungeonSubType.DUNGEON_SUB_TALENT, false));
        assertTrue(InvestigationMonsterDropHelper.allowsDomainMaterials(
                DungeonSubType.DUNGEON_SUB_WEAPON, false));
        assertTrue(InvestigationMonsterDropHelper.allowsDomainMaterials(
                DungeonSubType.DUNGEON_SUB_RELIQUARY, false));
    }

    @Test
    void bossStoryAndUnknownDomainsStayExcluded() {
        assertFalse(InvestigationMonsterDropHelper.allowsDomainMaterials(
                DungeonSubType.DUNGEON_SUB_BOSS, false));
        assertFalse(InvestigationMonsterDropHelper.allowsDomainMaterials(
                DungeonSubType.DUNGEON_SUB_NONE, false));
        assertFalse(InvestigationMonsterDropHelper.allowsDomainMaterials(null, false));
    }

    @Test
    void abyssNeverGrantsRegularEnemyMaterials() {
        for (var subType : DungeonSubType.values()) {
            assertFalse(InvestigationMonsterDropHelper.allowsDomainMaterials(subType, true));
        }
        assertFalse(InvestigationMonsterDropHelper.allowsDomainMaterials(null, true));
    }
}
