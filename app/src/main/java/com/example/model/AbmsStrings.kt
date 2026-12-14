package com.example.model

data class ManualGuideSection(
    val id: String,
    val screenKey: String,
    val titleEn: String,
    val titleUr: String,
    val searchKeywords: String,
    val summaryEn: String,
    val summaryUr: String,
    val stepsEn: List<String>,
    val stepsUr: List<String>,
    val visualNodesEn: List<String>,
    val visualNodesUr: List<String>
)

object AbmsStrings {
    fun t(lang: AppLanguage, en: String, ur: String): String =
        if (lang == AppLanguage.UR) ur else en

    val manualSections: List<ManualGuideSection> = listOf(
        ManualGuideSection(
            id = "login",
            screenKey = "LOGIN",
            titleEn = "1. Login, PIN & Fingerprint",
            titleUr = "1. لاگ ان، پن اور فنگر پرنٹ",
            searchKeywords = "login pin fingerprint code abms employee how to sign in لاگ ان پن فنگر پرنٹ",
            summaryEn = "Sign in securely using your Employee Code & PIN, or Owner Fingerprint. Connect Google Cloud Sync for automatic Web & APK backup.",
            summaryUr = "اپنے ایمپلائی کوڈ اور پن یا اونر فنگر پرنٹ سے لاگ ان کریں۔ ویب اور اے پی کے سنک کے لیے گوگل سنک جوڑیں۔",
            stepsEn = listOf(
                "Enter your Employee Code (e.g. ABMS-AHMER-4829) and 4-digit PIN.",
                "Owner can tap Fingerprint Login for instant biometric unlock.",
                "Tap User Manual anytime without logging in or entering PIN.",
                "Connect Google Sync to enable real-time cloud sync & daily 3 AM PKT backups."
            ),
            stepsUr = listOf(
                "اپنا ایمپلائی کوڈ (مثلاً ABMS-AHMER-4829) اور 4 ہندسوں کا پن درج کریں۔",
                "اونر فوری ان لاک کے لیے فنگر پرنٹ لاگ ان دبا سکتا ہے۔",
                "لاگ ان یا پن کے بغیر کسی بھی وقت یوزر مینول کھولیں۔",
                "کلاؤڈ سنک اور روزانہ صبح 3 بجے بیک اپ کے لیے گوگل سنک جوڑیں۔"
            ),
            visualNodesEn = listOf("ABMS Logo", "Employee Code", "PIN / Fingerprint", "Dashboard"),
            visualNodesUr = listOf("ABMS لوگو", "ایمپلائی کوڈ", "پن / فنگر پرنٹ", "ڈیش بورڈ")
        ),
        ManualGuideSection(
            id = "dashboard",
            screenKey = AppScreen.DASHBOARD.code,
            titleEn = "2. Dashboard Overview",
            titleUr = "2. ڈیش بورڈ کا جائزہ",
            searchKeywords = "dashboard pending dispatched important kaam low stock qr scanner ڈیش بورڈ بقایا ڈسپیچ اہم کام",
            summaryEn = "View Welcome Ahmer + Code ABMS-AHMER-4829, overdue payment alerts, pending invoices, not dispatched orders, low stock alerts, Important Kaam, and quick flows.",
            summaryUr = "خوش آمدید احمر + کوڈ، واجب الادا رقم الرٹ، زیر التواء آرڈرز، کم اسٹاک الرٹ اور اہم کام ایک جگہ دیکھیں۔",
            stepsEn = listOf(
                "Check Payment Due and Low Stock Alert rows highlighted at the top.",
                "Tap Pending or Not Dispatched to jump straight to open invoices.",
                "Add daily reminders inside Important Kaam and tick when completed.",
                "Launch QR Scanner, Sale Flow, Purchase Flow, or Daily Closing in one tap."
            ),
            stepsUr = listOf(
                "اوپر واجب الادا رقم اور کم اسٹاک الرٹ کی قطاریں دیکھیں۔",
                "زیر التواء یا غیر ڈسپیچ انوائس دیکھنے کے لیے متعلقہ قطار پر ٹیپ کریں۔",
                "اہم کام میں روزانہ کی یاد دہانی شامل کریں اور مکمل ہونے پر ٹک کریں۔",
                "کیو آر اسکینر، سیل، پرچیز یا ڈیلی کلوزنگ ایک کلک میں کھولیں۔"
            ),
            visualNodesEn = listOf("Payment Due", "Low Stock", "Important Kaam", "Quick Flows"),
            visualNodesUr = listOf("واجب الادا", "کم اسٹاک", "اہم کام", "فوری بٹن")
        ),
        ManualGuideSection(
            id = "purchase",
            screenKey = AppScreen.PURCHASE.code,
            titleEn = "3. Purchase & QR Sticker Print",
            titleUr = "3. خریداری اور کیو آر اسٹیکر پرنٹ",
            searchKeywords = "purchase buy item sku qr sticker print 8 fields same rule khareed خریداری نیا آئٹم اسٹیکر",
            summaryEn = "Search existing items first. If all 8 attributes match, ABMS blocks duplicate SKU creation and adds quantity to the existing item.",
            summaryUr = "پہلے موجودہ آئٹم تلاش کریں۔ اگر تمام 8 فیلڈز ایک جیسی ہوں تو نیا ایس کے یو نہیں بنے گا بلکہ صرف مقدار شامل ہوگی۔",
            stepsEn = listOf(
                "Use Search at top: if the item exists, only that item opens to add quantity.",
                "For a new entry, fill Category, Sub, Colour, Size, Shape, 1TP, Unit, Batch, Cent, Price, Qty, and Remarks.",
                "If all 8 identity fields match an existing SKU, ABMS blocks creating a duplicate QR.",
                "Tap New Entry to auto-generate SKU ID + Name + QR, then Print Sticker or Back."
            ),
            stepsUr = listOf(
                "اوپر سرچ استعمال کریں: اگر آئٹم موجود ہو تو صرف وہی کھلے گا۔",
                "نئے اندراج کے لیے کیٹیگری، سب، رنگ، سائز، شکل، 1TP، یونٹ، بیچ، سینٹ، قیمت، مقدار اور ریمارکس بھریں۔",
                "اگر تمام 8 فیلڈز موجودہ آئٹم سے ملیں تو ڈپلیکیٹ کیو آر بلاک ہو جائے گا۔",
                "نیا آئٹم محفوظ کریں، خودکار کیو آر بنے گا، پھر پرنٹ اسٹیکر یا بیک دبائیں۔"
            ),
            visualNodesEn = listOf("Search Existing", "8-Field Check", "Auto SKU + QR", "Print Sticker"),
            visualNodesUr = listOf("تلاش کریں", "8 فیلڈز چیک", "خودکار کیو آر", "اسٹیکر پرنٹ")
        ),
        ManualGuideSection(
            id = "sale",
            screenKey = AppScreen.SALE.code,
            titleEn = "4. Sale, Cart & Return (Wapsi)",
            titleUr = "4. فروخت، کارٹ اور واپسی",
            searchKeywords = "sale kaise karein sell cart price 10% 15% 20% return wapsi سیل کیسے کریں فروخت واپسی",
            summaryEn = "Filter matching stock using 8 attributes, click a row to price from Cost PKR (+10%/15%/20%/Custom/Manual), add to cart, checkout, or process Returns.",
            summaryUr = "فلٹرز سے اسٹاک تلاش کریں، لاگت پر منافع فیصد (+10%/15%/20%) یا دستی قیمت لگائیں، کارٹ میں شامل کریں یا واپسی درج کریں۔",
            stepsEn = listOf(
                "Filter by Size, Category, Sub, Color, Shape, 1TP, Unit, or Batch and tap SEARCH.",
                "Tap any matching single-line row. In Hand stock is locked read-only.",
                "Enter Qty and choose Cost PKR + 10% / 15% / 20% / Custom % / Manual, then Add to Cart.",
                "Select Customer, Payment Method (Cash/Bank/JazzCash/EasyPaisa), Paid amount, and Save + Send Invoice.",
                "Use the Return button anytime to return sold items back to Inventory and adjust Customer Balance."
            ),
            stepsUr = listOf(
                "سائز، کیٹیگری، رنگ، شکل یا بیچ سے فلٹر لگائیں اور SEARCH دبائیں۔",
                "کسی بھی قطار پر کلک کریں؛ دستیاب اسٹاک لاک اور ریڈ اونلی ہے۔",
                "مقدار درج کریں اور لاگت پر 10%/15%/20% یا دستی قیمت منتخب کر کے کارٹ میں شامل کریں۔",
                "کسٹمر اور ادائیگی کا طریقہ (نقد/بینک/جاز کیش/ایزی پیسہ) چنیں اور انوائس محفوظ کر کے بھیجیں۔",
                "واپسی کے لیے Return بٹن استعمال کریں تاکہ اسٹاک واپس آئے اور بیلنس کم ہو۔"
            ),
            visualNodesEn = listOf("Filter & Search", "Price % / Manual", "Cart Checkout", "Send / Return"),
            visualNodesUr = listOf("فلٹر اور تلاش", "قیمت فیصد", "کارٹ بل", "ارسال / واپسی")
        ),
        ManualGuideSection(
            id = "inventory",
            screenKey = AppScreen.INVENTORY.code,
            titleEn = "5. Inventory & RMB Costing",
            titleUr = "5. انوینٹری اور لاگت کا حساب",
            searchKeywords = "inventory stock cent rmb freight ferigd sea air cost pkr اسٹاک سینٹ لاگت",
            summaryEn = "Inspect single-line stock tables with Vendor Rate in RMB (Cent), single-line Freight (By Sea / By Air), optional RMB-to-PKR conversion, and auto Cost PKR.",
            summaryUr = "سنگل لائن اسٹاک ٹیبل میں RMB سینٹ، فریٹ (سمندری/ہوائی) اور RMB سے PKR لاگت کا مکمل حساب دیکھیں۔",
            stepsEn = listOf(
                "Cent shows Vendor Rate in RMB; e.g. 500000 x 0.021 RMB = 10500 RMB.",
                "Freight appears in one line as 'Freight 1.80 By Sea' or 'Freight 1.65 By Air'.",
                "Enter or update RMB to PKR rate (optional) to compute Cost PKR.",
                "Use Bulk Excel Import/Export inside Purchase, Vendor, or Customer."
            ),
            stepsUr = listOf(
                "سینٹ RMB ریٹ دکھاتا ہے، مثلاً 500000 x 0.021 RMB = 10500 RMB۔",
                "فریٹ ایک ہی لائن میں 'Freight 1.80 By Sea' یا 'By Air' کی صورت میں نظر آتا ہے۔",
                "لاگت PKR جاننے کے لیے اختیاری RMB تا PKR ریٹ درج کریں۔",
                "بلک ایکسل امپورٹ/ایکسپورٹ Purchase، Vendor اور Customer میں دستیاب ہے۔"
            ),
            visualNodesEn = listOf("Cent x Qty RMB", "Freight Line", "RMB -> PKR", "Stock Table"),
            visualNodesUr = listOf("سینٹ RMB", "فریٹ لائن", "لاگت PKR", "اسٹاک")
        ),
        ManualGuideSection(
            id = "shipments",
            screenKey = AppScreen.SHIPMENTS.code,
            titleEn = "6. Shipments & Party Details",
            titleUr = "6. شپمنٹس اور پارٹی تفصیلات",
            searchKeywords = "shipments sea air box weight days detail supplier rate amount paid شپمنٹ سمندری ہوائی",
            summaryEn = "Track Sea & Air shipments with dynamic daily Days count, Amount = Weight x Rate, double-entry blocking, and per-shipment Party Items + Payment History.",
            summaryUr = "سمندری اور ہوائی شپمنٹس، روزانہ دنوں کی گنتی، وزن ضرب ریٹ اور ہر شپمنٹ کے اندر پارٹی آئٹمز اور ادائیگیاں دیکھیں۔",
            stepsEn = listOf(
                "Top summary shows Total, By Sea, By Air, Total Amount, Paid, and Balance.",
                "Filter All / By Sea / By Air. Days = Today - Shipment Date + 1.",
                "Same Date + Supplier + Box + Weight is blocked unless Owner overrides with reason.",
                "Tap Detail on any shipment row to view Party Items and record partial/full payments."
            ),
            stepsUr = listOf(
                "اوپر کل شپمنٹس، سمندری، ہوائی، کل رقم، ادا شدہ اور بقایا نظر آتا ہے۔",
                "All / By Sea / By Air فلٹر لگائیں۔ دن = آج - شپمنٹ تاریخ + 1۔",
                "ایک ہی تاریخ، سپلائر، باکس اور وزن کی ڈبل انٹری بلاک ہے۔",
                "کسی بھی شپمنٹ کی Detail پر کلک کر کے پارٹی آئٹمز اور ادائیگی کی تاریخ دیکھیں۔"
            ),
            visualNodesEn = listOf("Summary Strip", "11-Col Table", "Days + 1", "Detail Modal"),
            visualNodesUr = listOf("خلاصہ", "شپمنٹ ٹیبل", "دن + 1", "پارٹی تفصیل")
        ),
        ManualGuideSection(
            id = "reports",
            screenKey = AppScreen.REPORTS.code,
            titleEn = "7. 13 Business Reports & Exports",
            titleUr = "7. 13 کاروباری رپورٹس اور ایکسپورٹ",
            searchKeywords = "reports profit ledger bank expense carry dispatch postmortem pdf excel رپورٹ منافع لیجر بینک",
            summaryEn = "Access 13 comprehensive reports filtered by Date From-To, Mode, and Search, gated per employee by Role Assign, with Excel CSV & PDF download.",
            summaryUr = "تاریخ، شپمنٹ موڈ اور سرچ فلٹر کے ساتھ 13 مکمل رپورٹس دیکھیں اور پی ڈی ایف یا ایکسل میں ڈاؤن لوڈ کریں۔",
            stepsEn = listOf(
                "Select Date From - To, All / By Sea / By Air, and Search keyword.",
                "Switch across the 13 reports (Sale, Purchase, Stock, Profit, Shipment, Payment Due, Vendor/Customer Ledgers, Item Postmortem, Dispatch, Extra Expense, Carry, Bank).",
                "Send Customer or Vendor Ledgers directly via WhatsApp, Email, ABMS Chat, or PDF.",
                "Owner controls which reports each staff member can access in Settings -> Role Assign."
            ),
            stepsUr = listOf(
                "تاریخ سے تاریخ تک، موڈ اور سرچ فلٹر منتخب کریں۔",
                "13 رپورٹس (سیل، خریداری، اسٹاک، منافع، شپمنٹ، واجب الادا، لیجر، پوسٹ مارٹم، ڈسپیچ، اخراجات، کیری، بینک) دیکھیں۔",
                "کسٹمر یا سپلائر لیجر براہ راست واٹس ایپ، ای میل یا چیٹ پر بھیجیں۔",
                "اونر سیٹنگز میں طے کرتا ہے کہ کون سا ملازم کون سی رپورٹ دیکھ سکتا ہے۔"
            ),
            visualNodesEn = listOf("Date & Mode", "13 Reports", "Send Ledger", "CSV & PDF"),
            visualNodesUr = listOf("فلٹر", "13 رپورٹس", "لیجر ارسال", "ایکسپورٹ")
        ),
        ManualGuideSection(
            id = "settings",
            screenKey = AppScreen.SETTINGS.code,
            titleEn = "8. Settings, Roles, Master Data & Audit",
            titleUr = "8. سیٹنگز، رولز، ماسٹر ڈیٹا اور آڈٹ",
            searchKeywords = "settings company profile logo role assign master data backup audit log theme font urdu سیٹنگز لوگو ماسٹر ڈیٹا",
            summaryEn = "Manage Company Profile & Logo, Light/Dark theme, Font Size, Urdu/English, Role Assign, Master Data dropdowns, 30-day Backups, and Owner Audit Log.",
            summaryUr = "کمپنی پروفائل اور لوگو، لائٹ/ڈارک موڈ، فونٹ سائز، اردو/انگلش، رول اسائن، ماسٹر ڈیٹا اور آڈٹ لاگ کنٹرول کریں۔",
            stepsEn = listOf(
                "A) App Info (ABMS Name & Logo) is permanently locked.",
                "B) Edit Company Name, Address, Phone, Email, upload Company Logo, toggle Light/Dark, Font Size, and Low Stock Limit.",
                "C) Owner configures per-employee PIN, Edit/Delete/Chat permissions, Allowed Screens, and Allowed Reports.",
                "D) Add Master Data options (Category, Unit, Colour, Size, etc.) — duplicates are blocked case-insensitively and new entries appear everywhere immediately.",
                "F) Only Owner can view the complete Audit Log of edits, deletes, and double-entry overrides."
            ),
            stepsUr = listOf(
                "A) ایپ کا نام ABMS اور لوگو مستقل طور پر لاک ہیں۔",
                "B) کمپنی پروفائل، لوگو اپلوڈ، لائٹ/ڈارک، فونٹ سائز اور کم اسٹاک حد سیٹ کریں۔",
                "C) اونر ہر ملازم کے لیے اسکرینز، رپورٹس اور ایڈٹ/ڈیلیٹ کی اجازت مقرر کرتا ہے۔",
                "D) نیا ماسٹر ڈیٹا شامل کریں جو فوری طور پر خریداری اور فروخت میں ظاہر ہوگا۔",
                "F) ترمیم، ڈیلیٹ اور اوور رائیڈ کا مکمل آڈٹ لاگ صرف اونر دیکھ سکتا ہے۔"
            ),
            visualNodesEn = listOf("Company Logo", "Role Assign", "Master Data", "Owner Audit"),
            visualNodesUr = listOf("کمپنی لوگو", "رول اسائن", "ماسٹر ڈیٹا", "آڈٹ لاگ")
        ),
        ManualGuideSection(
            id = "chat",
            screenKey = AppScreen.CHAT.code,
            titleEn = "9. In-App Chat & File Sharing",
            titleUr = "9. ایپ چیٹ اور فائل شیئرنگ",
            searchKeywords = "chat message photo pdf voice invoice qr offline queue چیٹ پیغام تصویر وائس",
            summaryEn = "1-to-1 and Group Chat supporting Text, Photo, PDF, Invoice, QR, and Voice notes up to 50MB with automatic offline queue sending.",
            summaryUr = "ون ٹو ون اور گروپ چیٹ جس میں ٹیکسٹ، فوٹو، پی ڈی ایف، انوائس، کیو آر اور 50MB تک وائس میسج آف لائن کیو کے ساتھ موجود ہیں۔",
            stepsEn = listOf(
                "Select Group Chat or any Employee 1-to-1 room from the Chat tab.",
                "Send text or attach Photo, PDF (up to 50MB), Invoice, Item QR, or record a Voice note.",
                "Messages composed offline are queued locally and sent automatically when online.",
                "Chat access is controlled by Owner in Settings -> Role Assign."
            ),
            stepsUr = listOf(
                "چیٹ ٹیب سے گروپ چیٹ یا کسی ملازم کے ساتھ 1-to-1 چیٹ منتخب کریں۔",
                "ٹیکسٹ، فوٹو، پی ڈی ایف (زیادہ سے زیادہ 50MB)، انوائس، کیو آر یا وائس نوٹ بھیجیں۔",
                "آف لائن بھیجے گئے پیغامات محفوظ رہتے ہیں اور آن لائن ہونے پر خودکار ارسال ہوتے ہیں۔",
                "چیٹ کی اجازت اونر رول اسائن سے کنٹرول کرتا ہے۔"
            ),
            visualNodesEn = listOf("1-to-1 / Group", "Photo / PDF / Voice", "Invoice / QR", "Offline Queue"),
            visualNodesUr = listOf("گروپ / ذاتی", "فائل / وائس", "انوائس / کیو آر", "آف لائن کیو")
        ),
        ManualGuideSection(
            id = "invoice_send",
            screenKey = "INVOICE_SEND",
            titleEn = "10. Send Invoice & Ledger",
            titleUr = "10. انوائس اور لیجر بھیجنا",
            searchKeywords = "send invoice ledger whatsapp email pdf offline انوائس واٹس ایپ ای میل پی ڈی ایف",
            summaryEn = "After every Sale or inside any Ledger, generate branded PDFs immediately (even offline) and send via WhatsApp, Email, ABMS Chat, or PDF Download.",
            summaryUr = "ہر فروخت کے بعد یا لیجر میں برانڈڈ پی ڈی ایف فوری بنائیں (آف لائن بھی) اور واٹس ایپ، ای میل یا چیٹ سے بھیجیں۔",
            stepsEn = listOf(
                "After confirming a Sale, tap Send Invoice; in Reports 7/8 or Directory, tap Send Ledger.",
                "Choose WhatsApp (auto-targets customer phone), Email with PDF, ABMS Chat, or PDF Download.",
                "PDF includes Company Logo, Name, Address, Phone, Email, Items, Qty, Price, Paid & Balance.",
                "Offline? PDF generates immediately on device and pending sends queue until online."
            ),
            stepsUr = listOf(
                "فروخت مکمل ہونے پر Send Invoice یا لیجر میں Send Ledger دبائیں۔",
                "واٹس ایپ، ای میل مع پی ڈی ایف، ABMS چیٹ یا پی ڈی ایف ڈاؤن لوڈ چنیں۔",
                "پی ڈی ایف میں کمپنی لوگو، پتہ، فون، ای میل، آئٹمز اور مکمل بیلنس شامل ہوتا ہے۔",
                "آف لائن ہونے پر بھی پی ڈی ایف فوراً بن جاتا ہے اور آن لائن ہونے پر بھیجا جا سکتا ہے۔"
            ),
            visualNodesEn = listOf("Generate PDF", "WhatsApp", "Email + PDF", "ABMS Chat"),
            visualNodesUr = listOf("پی ڈی ایف", "واٹس ایپ", "ای میل", "چیٹ")
        ),
        ManualGuideSection(
            id = "backup",
            screenKey = "BACKUP",
            titleEn = "11. Auto Sync & 3:00 AM PKT Backup",
            titleUr = "11. آٹو سنک اور روزانہ بیک اپ",
            searchKeywords = "backup restore 3am pakistan time auto sync offline badge بیک اپ بحال آٹو سنک",
            summaryEn = "Local Room + Firebase Firestore sync automatically with duplicate protection, plus automated daily 3:00 AM Pakistan Time cloud backups retained for 30 days.",
            summaryUr = "مقامی اسٹوریج اور فائر بیس آٹو سنک، آف لائن بیج اور روزانہ صبح 3 بجے پاکستان وقت کے مطابق 30 دن کے کلاؤڈ بیک اپ۔",
            stepsEn = listOf(
                "All changes save locally first so the app works seamlessly offline.",
                "Top bar shows Offline badge when disconnected and auto-syncs without duplicates when online.",
                "Daily backup runs at 3:00 AM PKT and keeps the last 30 days.",
                "Go to Settings -> Backup to see Last Backup Time, trigger Backup Now, or Restore any snapshot."
            ),
            stepsUr = listOf(
                "ہر تبدیلی پہلے مقامی ڈیٹا بیس میں محفوظ ہوتی ہے تاکہ آف لائن کام رکے نہیں۔",
                "انٹرنیٹ نہ ہونے پر Offline بیج نظر آتا ہے اور آن لائن ہوتے ہی ڈپلیکیٹ کے بغیر سنک ہوتا ہے۔",
                "روزانہ رات 3:00 بجے PKT بیک اپ بنتا ہے اور 30 دن تک محفوظ رہتا ہے۔",
                "سیٹنگز -> بیک اپ سے آخری بیک اپ کا وقت دیکھیں یا کوئی بھی بیک اپ بحال کریں۔"
            ),
            visualNodesEn = listOf("Local Save", "Offline Badge", "Auto Sync", "30-Day Restore"),
            visualNodesUr = listOf("مقامی محفوظ", "آف لائن بیج", "آٹو سنک", "بحالی")
        ),
        ManualGuideSection(
            id = "daily_closing",
            screenKey = AppScreen.DAILY_CLOSING.code,
            titleEn = "12. Daily Closing Summary",
            titleUr = "12. ڈیلی کلوزنگ خلاصہ",
            searchKeywords = "daily closing today sale cash bank jazzcash easypaisa balance ڈیلی کلوزنگ آج کی فروخت نقد بینک",
            summaryEn = "Review Today's Sale, Cash, Bank, JazzCash, EasyPaisa, Purchases, Expenses, and Net Closing Balance on a single one-page sheet.",
            summaryUr = "آج کی کل فروخت، نقد، بینک، جاز کیش، ایزی پیسہ، اخراجات اور کلوزنگ بیلنس ایک ہی صفحے پر دیکھیں۔",
            stepsEn = listOf(
                "Tap Daily Closing from the Dashboard.",
                "Inspect Today's Total Sales, Returns, Purchases, Expenses, and Carry.",
                "Verify exact channel totals for Cash, Bank, JazzCash, and EasyPaisa.",
                "Tap Export PDF to print or share the end-of-day closing sheet."
            ),
            stepsUr = listOf(
                "ڈیش بورڈ سے ڈیلی کلوزنگ کھولیں۔",
                "آج کی کل فروخت، واپسی، خریداری، اخراجات اور کیری دیکھیں۔",
                "نقد، بینک، جاز کیش اور ایزی پیسہ کا الگ الگ حساب چیک کریں۔",
                "دن کے اختتام پر شیٹ پرنٹ یا شیئر کرنے کے لیے پی ڈی ایف بنائیں۔"
            ),
            visualNodesEn = listOf("Today Sale", "Cash / Bank", "Expenses", "Closing PDF"),
            visualNodesUr = listOf("آج کی فروخت", "نقد / بینک", "اخراجات", "کلوزنگ پی ڈی ایف")
        )
    )
}
