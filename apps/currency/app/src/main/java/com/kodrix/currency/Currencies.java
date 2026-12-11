package com.kodrix.currency;

/** The currencies the app knows: code, name and flag. */
public final class Currencies {
    private Currencies() {
    }

    public static final String[][] ALL = {
            {"USD", "US Dollar", "🇺🇸"}, {"EUR", "Euro", "🇪🇺"}, {"GBP", "British Pound", "🇬🇧"},
            {"BDT", "Bangladeshi Taka", "🇧🇩"}, {"INR", "Indian Rupee", "🇮🇳"}, {"PKR", "Pakistani Rupee", "🇵🇰"},
            {"NPR", "Nepalese Rupee", "🇳🇵"}, {"LKR", "Sri Lankan Rupee", "🇱🇰"}, {"MYR", "Malaysian Ringgit", "🇲🇾"},
            {"SGD", "Singapore Dollar", "🇸🇬"}, {"IDR", "Indonesian Rupiah", "🇮🇩"}, {"THB", "Thai Baht", "🇹🇭"},
            {"PHP", "Philippine Peso", "🇵🇭"}, {"VND", "Vietnamese Dong", "🇻🇳"}, {"SAR", "Saudi Riyal", "🇸🇦"},
            {"AED", "UAE Dirham", "🇦🇪"}, {"QAR", "Qatari Riyal", "🇶🇦"}, {"KWD", "Kuwaiti Dinar", "🇰🇼"},
            {"OMR", "Omani Rial", "🇴🇲"}, {"BHD", "Bahraini Dinar", "🇧🇭"}, {"JPY", "Japanese Yen", "🇯🇵"},
            {"CNY", "Chinese Yuan", "🇨🇳"}, {"KRW", "South Korean Won", "🇰🇷"}, {"HKD", "Hong Kong Dollar", "🇭🇰"},
            {"AUD", "Australian Dollar", "🇦🇺"}, {"NZD", "New Zealand Dollar", "🇳🇿"}, {"CAD", "Canadian Dollar", "🇨🇦"},
            {"CHF", "Swiss Franc", "🇨🇭"}, {"SEK", "Swedish Krona", "🇸🇪"}, {"NOK", "Norwegian Krone", "🇳🇴"},
            {"DKK", "Danish Krone", "🇩🇰"}, {"TRY", "Turkish Lira", "🇹🇷"}, {"ZAR", "South African Rand", "🇿🇦"},
            {"EGP", "Egyptian Pound", "🇪🇬"}, {"NGN", "Nigerian Naira", "🇳🇬"}, {"BRL", "Brazilian Real", "🇧🇷"},
            {"MXN", "Mexican Peso", "🇲🇽"}, {"RUB", "Russian Ruble", "🇷🇺"},
    };

    public static String[] find(String code) {
        for (String[] c : ALL) if (c[0].equals(code)) return c;
        return new String[]{code, code, "🏳️"};
    }
}
