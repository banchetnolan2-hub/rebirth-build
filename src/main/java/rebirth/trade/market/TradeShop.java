package rebirth.trade.market;

import java.util.LinkedHashMap;
import java.util.Map;

/** Boutique de la Bourse : deco, accessoires et ecrans, payes en RD. */
public final class TradeShop {
    private TradeShop() {}

    public static final Map<String, Integer> PRICES = new LinkedHashMap<>();

    static {
        String[][] p = {
                {"trading_station", "500"}, {"market_screen", "200"}, {"ticker_wall", "150"}, {"desk_monitors", "600"},
                {"trader_desk", "300"}, {"trader_chair", "150"}, {"desk_lamp", "80"}, {"desk_phone", "120"}, {"filing_cabinet", "150"}, {"whiteboard", "120"},
                {"bull_statue", "2500"}, {"bear_statue", "2500"}, {"opening_bell", "1000"}, {"trade_globe", "800"}, {"market_clocks", "400"}, {"bourse_sign", "500"},
                {"cash_stack", "1000"}, {"gold_bars", "5000"}, {"safe", "1500"}, {"briefcase", "800"}, {"cash_counter", "400"},
                {"payment_terminal", "300"}, {"atm", "1200"}, {"price_alarm", "400"},
        };
        for (String[] x : p) PRICES.put(x[0], Integer.parseInt(x[1]));
    }
}
