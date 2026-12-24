package com.example.core

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.ProjectPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfExporter {
    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 44f
    private const val MARGIN_TOP = 44f
    private const val MARGIN_BOTTOM = 48f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN_X * 2).toInt()

    suspend fun exportProjectPlanPdf(
        context: Context,
        uri: Uri,
        plan: ProjectPlan
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val pdfDocument = PdfDocument()
            var pageNumber = 1
            var page = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = page.canvas
            var cursorY = MARGIN_TOP

            val headerBgPaint = Paint().apply {
                color = Color.parseColor("#0B1026")
                style = Paint.Style.FILL
            }
            val accentPaint = Paint().apply {
                color = Color.parseColor("#F97316")
                style = Paint.Style.FILL
            }
            val violetPaint = Paint().apply {
                color = Color.parseColor("#6D28D9")
                style = Paint.Style.FILL
            }
            val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C4B5FD")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.14f
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDBA74")
                textSize = 10f
            }
            val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5B21B6")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A2038")
                textSize = 10.5f
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 9f
            }

            fun drawFooter() {
                canvas.drawText(
                    "NIYALA SPARK — Made by NIYALA Group  |  Page $pageNumber",
                    MARGIN_X,
                    PAGE_HEIGHT - 22f,
                    footerPaint
                )
            }

            fun newPageIfNeeded(requiredHeight: Float) {
                if (cursorY + requiredHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    drawFooter()
                    pdfDocument.finishPage(page)
                    pageNumber++
                    page = pdfDocument.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    )
                    canvas = page.canvas
                    cursorY = MARGIN_TOP
                }
            }

            fun drawWrappedText(text: String, paint: TextPaint, leftOffset: Float = 0f, extraAfter: Float = 8f) {
                val width = (CONTENT_WIDTH - leftOffset).toInt().coerceAtLeast(100)
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2.5f, 1.0f)
                    .build()
                newPageIfNeeded(layout.height + extraAfter)
                canvas.save()
                canvas.translate(MARGIN_X + leftOffset, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += layout.height + extraAfter
            }

            fun drawSection(heading: String, body: String? = null, items: List<String> = emptyList(), numbered: Boolean = false) {
                newPageIfNeeded(44f)
                canvas.drawRect(MARGIN_X, cursorY + 2f, MARGIN_X + 4f, cursorY + 15f, violetPaint)
                canvas.drawText(heading, MARGIN_X + 10f, cursorY + 13f, sectionPaint)
                cursorY += 24f
                if (!body.isNullOrBlank()) {
                    drawWrappedText(body, bodyPaint, extraAfter = 12f)
                }
                if (items.isNotEmpty()) {
                    items.forEachIndexed { idx, item ->
                        val prefix = if (numbered) "${idx + 1}." else "•"
                        drawWrappedText("$prefix  $item", bodyPaint, leftOffset = 6f, extraAfter = 5f)
                    }
                    cursorY += 8f
                }
            }

            // Styled Brand Banner Header
            val titleLayout = StaticLayout.Builder.obtain(
                plan.projectTitle,
                0,
                plan.projectTitle.length,
                titlePaint,
                (CONTENT_WIDTH - 24).coerceAtLeast(120)
            ).setLineSpacing(2f, 1.0f).build()
            val headerHeight = 64f + titleLayout.height
            canvas.drawRoundRect(
                MARGIN_X - 8f,
                cursorY - 8f,
                PAGE_WIDTH - MARGIN_X + 8f,
                cursorY + headerHeight,
                14f,
                14f,
                headerBgPaint
            )
            canvas.drawRect(
                MARGIN_X - 8f,
                cursorY + headerHeight - 4f,
                PAGE_WIDTH - MARGIN_X + 8f,
                cursorY + headerHeight,
                accentPaint
            )
            canvas.drawText("NIYALA SPARK  •  SPARK CREATOR BLUEPRINT", MARGIN_X + 8f, cursorY + 16f, brandPaint)
            canvas.save()
            canvas.translate(MARGIN_X + 8f, cursorY + 28f)
            titleLayout.draw(canvas)
            canvas.restore()
            canvas.drawText(
                "Difficulty: ${plan.difficulty}   •   One spark can change everything.",
                MARGIN_X + 8f,
                cursorY + headerHeight - 14f,
                metaPaint
            )
            cursorY += headerHeight + 22f

            drawSection("Project Goal", body = plan.goal)
            drawSection("Overview & Description", body = plan.description)
            drawSection("Required Resources", items = plan.resources)
            drawSection("Development Stages", items = plan.stages, numbered = true)
            drawSection("Step-by-Step Action Plan", items = plan.steps, numbered = true)
            drawSection("Potential Problems & Risks", items = plan.potentialProblems)
            drawSection("Possible Improvements", items = plan.improvements)
            drawSection("Final Project Summary", body = plan.finalSummary)

            drawFooter()
            pdfDocument.finishPage(page)

            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open destination file for PDF export.")
            outputStream.use { stream ->
                pdfDocument.writeTo(stream)
            }
            pdfDocument.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
