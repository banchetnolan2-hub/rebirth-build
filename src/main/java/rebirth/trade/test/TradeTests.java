package rebirth.trade.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import rebirth.trade.RebirthTrade;
import rebirth.trade.market.*;

/** Tests automatiques de la Bourse (lances par la CI). */
@GameTestHolder(RebirthTrade.MODID)
@PrefixGameTestTemplate(false)
public class TradeTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void marketMoves(GameTestHelper h) {
        TradeData d = TradeData.get();
        if (d.assets.size() != 8) h.fail("il faut 6 entreprises + 2 cryptos : " + d.assets.size());
        Asset a = d.assets.get("MINR");
        double before = a.price;
        for (int i = 0; i < 3; i++) { Market.resetClock(); Market.second(d); }
        if (a.price == before) h.fail("le cours ne bouge pas");
        if (a.min.isEmpty()) h.fail("pas de bougie");
        Market.news(d, "BLOC", 20);
        if (d.news.isEmpty()) h.fail("pas d'actualite");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void leverageMath(GameTestHelper h) {
        Account.Pos p = new Account.Pos();
        p.entry = 100; p.lev = 100; p.margin = 10; p.qty = 10.0 * 100 / 100;
        if (Math.abs(p.liquidation() - 99.1) > 1e-6) h.fail("liquidation x100 attendue a 99,1 : " + p.liquidation());
        if (Math.abs(p.equity(101) - 20) > 1e-6) h.fail("+1 % en x100 doit doubler la mise : " + p.equity(101));
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void shopItemsExist(GameTestHelper h) {
        for (String id : TradeShop.PRICES.keySet()) {
            var it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(RebirthTrade.MODID, id));
            if (it == null || it == net.minecraft.world.item.Items.AIR) h.fail("objet de boutique inconnu : " + id);
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void giantScreenAssembles(GameTestHelper h) {
        var st = RebirthTrade.SCREEN.get().defaultBlockState();
        for (int x = 0; x < 3; x++) for (int y = 1; y < 3; y++) h.setBlock(new net.minecraft.core.BlockPos(x, y, 2), st);
        var lvl = h.getLevel();
        var m = rebirth.trade.block.ScreenBlock.master(lvl, h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 2)));
        int[] sz = rebirth.trade.block.ScreenBlock.size(lvl, m);
        if (sz[0] != 3 || sz[1] != 2) h.fail("écran 3x2 attendu, trouvé " + sz[0] + "x" + sz[1]);
        h.succeed();
    }
}
