package emu.grasscutter.game.combine;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.CombineData;
import emu.grasscutter.game.inventory.Inventory;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.proto.CombineRspOuterClass.CombineRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.utils.JsonUtils;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class CombinePreflightTest {
    @Test
    void overflowingCraftOutputIsRejectedBeforeChargingIngredients() throws Exception {
        var recipe = JsonUtils.decode(
                "{\"combineId\":2147480000,\"resultItemId\":201,\"resultItemCount\":3}",
                CombineData.class);
        var old = GameData.getCombineDataMap().put(recipe.getId(), recipe);
        try {
            var player = new NoPaymentPlayer();
            assertNull(new CombineManger(null).combineItem(player, recipe.getId(), 1431655766));
            assertEquals(Retcode.RET_COMBINE_COUNT_TOO_LARGE_VALUE,
                    CombineRsp.parseFrom(player.packet.getData()).getRetcode());
        } finally {
            if (old == null) GameData.getCombineDataMap().remove(recipe.getId());
            else GameData.getCombineDataMap().put(recipe.getId(), old);
        }
    }

    @Test
    void invalidStrongboxOutputNeverConsumesInputs() throws Exception {
        Field field = CombineManger.class.getDeclaredField("reliquaryDecomposeData");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Integer, List<Integer>> drops = (Map<Integer, List<Integer>>) field.get(null);
        int id = Integer.MAX_VALUE;
        var old = drops.get(id);
        try {
            for (var invalid : List.of(List.<Integer>of(), List.of(Integer.MAX_VALUE))) {
                drops.put(id, invalid);
                var player = new NoPaymentPlayer();
                new CombineManger(null).decomposeReliquaries(player, id, 1, List.of(1L, 2L, 3L));
                assertNotNull(player.packet);
            }
        } finally {
            if (old == null) drops.remove(id);
            else drops.put(id, old);
        }
    }

    private static final class NoPaymentPlayer extends Player {
        BasePacket packet;
        @Override public Inventory getInventory() {
            throw new AssertionError("Invalid output must be rejected before inventory access");
        }
        @Override public void sendPacket(BasePacket packet) { this.packet = packet; }
    }
}
