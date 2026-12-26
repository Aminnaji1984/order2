package ir.example.pishkharid

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var company: EditText
    private lateinit var marketer: Spinner
    private lateinit var requestDate: EditText
    private lateinit var address: EditText
    private lateinit var phone: EditText
    private lateinit var settlementTerms: EditText
    private lateinit var rowCount: EditText
    private lateinit var rowsContainer: LinearLayout
    private lateinit var requestNumber: TextView
    private val itemRows = mutableListOf<ItemRow>()
    private val marketers = listOf(
        "خانم الله وردی", "خانم فخاریان", "خانم آجورلو",
        "آقای پژمان", "آقای عبدالهی", "آقای عابدینی", "آقای نوروزی"
    )
    private val prefs by lazy { getSharedPreferences("offline_form", MODE_PRIVATE) }

    data class ItemRow(val name: EditText, val quantity: EditText, val price: EditText, val description: EditText)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        restoreDraft()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(247, 249, 247))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(root)
        setContentView(scroll)

        val header = TextView(this).apply {
            text = "فرم درخواست\nپیش‌خرید و طعم میزبان"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(23, 76, 56))
            setPadding(0, dp(8), 0, dp(18))
        }
        root.addView(header)
        requestNumber = TextView(this).apply {
            text = "شماره درخواست: ${nextRequestNumber()}"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(30, 80, 60))
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
            setBackgroundColor(Color.rgb(226, 239, 230))
        }
        root.addView(requestNumber, matchWrap())

        company = field(root, "نام شرکت", "نام شرکت را وارد کنید")
        addLabel(root, "نام بازاریاب")
        marketer = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, marketers)
        }
        root.addView(marketer, matchWrap())
        requestDate = field(root, "تاریخ", "مثلاً ۱۴۰۵/۰۱/۰۱")
        requestDate.setText(SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date()))
        address = field(root, "آدرس", "آدرس شرکت")
        phone = field(root, "تلفن", "شماره تماس")
        settlementTerms = field(root, "شرایط تسویه", "شرایط پرداخت و تسویه")

        addLabel(root, "تعداد ردیف کالا")
        val countLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        rowCount = EditText(this).apply {
            hint = "تعداد ردیف موردنیاز"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText("15")
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = roundedBackground(Color.WHITE)
        }
        countLine.addView(rowCount, LinearLayout.LayoutParams(0, dp(50), 1f))
        val makeRows = Button(this).apply {
            text = "ایجاد ردیف‌ها"
            setOnClickListener { createRowsFromCount() }
        }
        countLine.addView(makeRows, LinearLayout.LayoutParams(dp(132), dp(50)).apply { marginStart = dp(8) })
        root.addView(countLine, matchWrap())

        addLabel(root, "اقلام درخواستی")
        rowsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(rowsContainer, matchWrap())
        createRows(15)

        val save = Button(this).apply {
            text = "ذخیره درخواست"
            setOnClickListener {
                saveDraft()
                Toast.makeText(this@MainActivity, "درخواست روی گوشی ذخیره شد", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(save, matchWrap())
        val pdf = Button(this).apply {
            text = "تهیه PDF و ارسال برای مدیر"
            setOnClickListener { saveDraft(); createPdf() }
        }
        root.addView(pdf, matchWrap())
        val newRequest = Button(this).apply {
            text = "شروع درخواست جدید"
            setOnClickListener { startNewRequest() }
        }
        root.addView(newRequest, matchWrap())
        val footer = TextView(this).apply {
            text = "شرایط تسویه: ........................................\n\nامضاء بازاریاب: ........................    امضاء مدیر فروش: ........................"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(22), 0, 0)
            gravity = Gravity.CENTER
        }
        root.addView(footer, matchWrap())
    }

    private fun createRowsFromCount() {
        val count = rowCount.text.toString().toIntOrNull()
        if (count == null || count < 1) {
            Toast.makeText(this, "لطفاً تعداد معتبر و بزرگ‌تر از صفر وارد کنید", Toast.LENGTH_SHORT).show()
            return
        }
        createRows(count)
    }

    private fun createRows(count: Int) {
        rowsContainer.removeAllViews()
        itemRows.clear()
        for (i in 1..count) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(10))
                background = roundedBackground(Color.WHITE)
            }
            val title = TextView(this).apply {
                text = "ردیف $i"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.rgb(23, 76, 56))
            }
            card.addView(title)
            val name = miniField(card, "نام کالا")
            val quantity = miniField(card, "مقدار / تعداد").apply {
                inputType = android.text.InputType.TYPE_CLASS_TEXT
            }
            val price = miniField(card, "قیمت پیشنهادی")
            val description = miniField(card, "توضیحات")
            itemRows.add(ItemRow(name, quantity, price, description))
            rowsContainer.addView(card, matchWrap().apply { bottomMargin = dp(9) })
        }
    }

    private fun field(parent: LinearLayout, label: String, hintText: String): EditText {
        addLabel(parent, label)
        return EditText(this).apply {
            hint = hintText
            textSize = 15f
            setSingleLine(label != "آدرس")
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = roundedBackground(Color.WHITE)
            parent.addView(this, matchWrap().apply { bottomMargin = dp(4) })
        }
    }

    private fun miniField(parent: LinearLayout, hintText: String): EditText =
        EditText(this).apply {
            hint = hintText
            textSize = 14f
            setSingleLine(true)
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = roundedBackground(Color.rgb(248, 249, 248))
            parent.addView(this, matchWrap().apply { bottomMargin = dp(5) })
        }

    private fun addLabel(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(12), 0, dp(5))
        }, matchWrap())
    }

    private fun roundedBackground(color: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(8).toFloat()
            setStroke(dp(1), Color.rgb(218, 225, 219))
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun nextRequestNumber(): Int = prefs.getInt("last_request_number", 1000) + 1

    private fun saveDraft() {
        val data = JSONObject()
        data.put("number", requestNumber.text.toString().substringAfter(": ").toIntOrNull() ?: nextRequestNumber())
        data.put("company", company.text.toString())
        data.put("marketer", marketer.selectedItem?.toString() ?: marketers.first())
        data.put("date", requestDate.text.toString())
        data.put("address", address.text.toString())
        data.put("phone", phone.text.toString())
        data.put("settlementTerms", settlementTerms.text.toString())
        val arr = JSONArray()
        itemRows.forEach { row ->
            arr.put(JSONObject().apply {
                put("name", row.name.text.toString())
                put("quantity", row.quantity.text.toString())
                put("price", row.price.text.toString())
                put("description", row.description.text.toString())
            })
        }
        data.put("items", arr)
        prefs.edit()
            .putString("draft", data.toString())
            .putInt("last_request_number", data.optInt("number", nextRequestNumber()))
            .apply()
    }

    private fun restoreDraft() {
        val raw = prefs.getString("draft", null) ?: return
        try {
            val data = JSONObject(raw)
            company.setText(data.optString("company"))
            requestDate.setText(data.optString("date"))
            address.setText(data.optString("address"))
            phone.setText(data.optString("phone"))
            settlementTerms.setText(data.optString("settlementTerms"))
            val selected = marketers.indexOf(data.optString("marketer"))
            if (selected >= 0) marketer.setSelection(selected)
            val items = data.optJSONArray("items") ?: JSONArray()
            if (items.length() > 0) {
                rowCount.setText(items.length().toString())
                createRows(items.length())
                for (i in 0 until items.length()) {
                    val obj = items.getJSONObject(i)
                    itemRows[i].name.setText(obj.optString("name"))
                    itemRows[i].quantity.setText(obj.optString("quantity"))
                    itemRows[i].price.setText(obj.optString("price"))
                    itemRows[i].description.setText(obj.optString("description"))
                }
            }
            requestNumber.text = "شماره درخواست: ${data.optInt("number", nextRequestNumber())}"
        } catch (_: Exception) { }
    }

    private fun startNewRequest() {
        saveDraft()
        val number = nextRequestNumber()
        prefs.edit().putInt("last_request_number", number).remove("draft").apply()
        company.setText("")
        requestDate.setText(SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date()))
        address.setText("")
        phone.setText("")
        settlementTerms.setText("")
        marketer.setSelection(0)
        rowCount.setText("15")
        createRows(15)
        requestNumber.text = "شماره درخواست: $number"
        saveDraft()
        Toast.makeText(this, "درخواست جدید شماره $number آماده شد", Toast.LENGTH_SHORT).show()
    }

    private fun createPdf() {
        val html = buildPdfHtml()
        val web = WebView(this)
        web.settings.defaultTextEncodingName = "UTF-8"
        web.settings.javaScriptEnabled = false
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val file = File(cacheDir, "darkhast-${requestNumber.text.toString().substringAfter(": ").trim()}.pdf")
                val descriptor = ParcelFileDescriptor.open(
                    file, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_READ_WRITE
                )
                val adapter = view.createPrintDocumentAdapter("Pishkharid")
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                adapter.onLayout(null, attrs, CancellationSignal(), object : PrintDocumentAdapter.LayoutResultCallback() {
                    override fun onLayoutFinished(info: PrintDocumentInfo, changed: Boolean) {
                        adapter.onWrite(arrayOf(android.print.PageRange.ALL_PAGES), descriptor, CancellationSignal(),
                            object : PrintDocumentAdapter.WriteResultCallback() {
                                override fun onWriteFinished(pages: Array<out android.print.PageRange>) {
                                    descriptor.close()
                                    web.destroy()
                                    sharePdf(file)
                                }
                                override fun onWriteFailed(error: CharSequence?) {
                                    descriptor.close()
                                    web.destroy()
                                    Toast.makeText(this@MainActivity, "ساخت PDF ناموفق بود: $error", Toast.LENGTH_LONG).show()
                                }
                            })
                    }
                    override fun onLayoutFailed(error: CharSequence?) {
                        descriptor.close()
                        web.destroy()
                        Toast.makeText(this@MainActivity, "آماده‌سازی PDF ناموفق بود", Toast.LENGTH_LONG).show()
                    }
                }, null)
            }
        }
        web.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    }

    private fun buildPdfHtml(): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val rows = itemRows.mapIndexed { i, row ->
            "<tr><td>${i + 1}</td><td>${esc(row.name.text.toString())}</td><td>${esc(row.quantity.text.toString())}</td><td>${esc(row.price.text.toString())}</td><td>${esc(row.description.text.toString())}</td></tr>"
        }.joinToString("")
        val number = esc(requestNumber.text.toString().substringAfter(": ").trim())
        return """
            <!doctype html><html lang="fa" dir="rtl"><head><meta charset="UTF-8">
            <style>
            @page { size:A4; margin:14mm; }
            body { font-family: sans-serif; direction:rtl; color:#111; font-size:12pt; }
            h2 { text-align:center; margin:0 0 18px; font-size:19pt; }
            .meta { line-height:2.1; margin-bottom:16px; }
            table { width:100%; border-collapse:collapse; table-layout:fixed; }
            th,td { border:1px solid #222; padding:7px 4px; text-align:center; overflow-wrap:anywhere; }
            th { background:#eee; }
            .sign { margin-top:28px; display:flex; justify-content:space-between; }
            .note { margin-top:20px; }
            </style></head><body>
            <h2>فرم درخواست پیش‌خرید و طعم میزبان</h2>
            <div class="meta">
            <b>شماره درخواست:</b> $number<br>
            <b>تاریخ:</b> ${esc(requestDate.text.toString())}<br>
            <b>نام شرکت:</b> ${esc(company.text.toString())}<br>
            <b>نام بازاریاب:</b> ${esc(marketer.selectedItem?.toString() ?: "")}<br>
            <b>آدرس:</b> ${esc(address.text.toString())}<br>
            <b>تلفن:</b> ${esc(phone.text.toString())}<br>
            <b>شرایط تسویه:</b> ${esc(settlementTerms.text.toString())}
            </div>
            <table><thead><tr><th style="width:7%">ردیف</th><th style="width:25%">نام کالا</th><th style="width:14%">مقدار / تعداد</th><th style="width:18%">قیمت پیشنهادی</th><th>توضیحات</th></tr></thead>
            <tbody>$rows</tbody></table>
            <div class="sign"><span>امضاء بازاریاب: ........................</span><span>امضاء مدیر فروش: ........................</span></div>
            </body></html>
        """.trimIndent()
    }

    private fun sharePdf(file: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newUri(contentResolver, "PDF درخواست", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(intent, "ارسال PDF درخواست"))
        } catch (_: Exception) {
            Toast.makeText(this, "فایل PDF ساخته شد: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        }
    }
}
