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
        if (d.assets.size() < 20) h.fail("il manque des valeurs : " + d.assets.size());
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
}
