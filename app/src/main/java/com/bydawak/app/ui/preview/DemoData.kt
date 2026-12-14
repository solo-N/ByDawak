package com.bydawak.app.ui.preview

/**
 * Fixed demo data for the preview screens. Medicine names and prices are copied from
 * Joa's own catalogue asset (assets/catalogue/bydawak_catalogue.db), so every figure on
 * the board is a price he already has. Medicine names stay English, as Joa requires.
 */
object DemoData {

    data class Line(val name: String, val sub: String, val amount: String, val tag: String? = null)
    data class Person(val name: String, val sub: String, val owed: String, val initial: String)

    // Catalogue: PANADOL EXTRA 24 F.C. TABS. = 54.00 (unit), AUGMENTIN 1 GM 14 F.C.TABS. = 210.00 (box)
    val tillLines = listOf(
        Line("PANADOL EXTRA 24 F.C. TABS", "علبة × 2  ·  54.00 ج.م", "108.00"),
        Line("AUGMENTIN 1 GM 14 F.C.TABS", "علبة × 1  ·  210.00 ج.م", "210.00")
    )

    // Catalogue: 54.00 / 24.00 / 72.00 / 18.00 (flag review). Names are kept short enough
    // to print whole in the card at 360dp - a clipped medicine name is a defect.
    val medicines = listOf(
        Line("PANADOL EXTRA 24 F.C. TABS", "بنادول إكسترا 24 قرص  ·  علبة", "54.00"),
        Line("CETAMOL 500 MG 20 TABS", "سيتامول 500 مجم  ·  علبة", "24.00"),
        Line("CONCOR 5 MG 30 F.C. TABS", "كونكور 5 مجم  ·  علبة", "72.00"),
        Line("REGNAVIT 30 F.C.TAB", "ريجنافيت  ·  علبة", "18.00", "راجع السعر")
    )

    // 2 × 54.00 = 108.00 ; 1 × 72.00 = 72.00
    val invoiceLines = listOf(
        Line("PANADOL EXTRA 24 F.C. TABS", "علبة × 2  ·  54.00 ج.م", "108.00"),
        Line("CONCOR 5 MG 30 F.C. TABS", "علبة × 1  ·  72.00 ج.م", "72.00")
    )

    val customers = listOf(
        Person("صيدلية النور", "آخر فاتورة 12 ديسمبر  ·  5 فواتير", "640.00", "ن"),
        Person("أ. محمود السيد", "آخر فاتورة 13 ديسمبر  ·  3 فواتير", "460.00", "م"),
        Person("م. كريم منصور", "آخر فاتورة 11 ديسمبر  ·  فاتورتان", "220.00", "ك"),
        Person("م. هدى فتحي", "آخر فاتورة 10 ديسمبر  ·  فاتورة واحدة", "140.00", "هـ"),
        Person("أ. سامي عبد الله", "مسدد بالكامل  ·  لا مستحقات", "0.00", "س")
    )
}
