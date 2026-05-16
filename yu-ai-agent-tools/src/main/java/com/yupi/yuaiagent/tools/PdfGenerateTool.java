package com.yupi.yuaiagent.tools;

import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Text;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * PDF 生成工具，使用 iText 7 创建 PDF 文档
 */
@Slf4j
@Component
public class PdfGenerateTool {

    private static final String CHINESE_FONT_PATH = "C:/Windows/Fonts/simsun.ttc,0";

    @Tool(description = "Generate a PDF document with the given title and content, saved to the specified file path.")
    public String generatePdf(
            @ToolParam(description = "The title of the PDF document") String title,
            @ToolParam(description = "The text content for the PDF body") String content,
            @ToolParam(description = "The file path where the PDF will be saved") String outputPath
    ) {
        log.info("Generating PDF: {} at: {}", title, outputPath);

        try {
            Path path = Paths.get(outputPath);

            // 自动创建父目录
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
                log.info("Created parent directories: {}", parent);
            }

            PdfWriter writer = new PdfWriter(outputPath);
            PdfDocument pdfDoc = new PdfDocument(writer);
            Document document = new Document(pdfDoc);

            // 尝试加载中文字体，失败则使用默认字体
            PdfFont font = loadChineseFont();

            // 标题（大字体加粗）
            Text titleText = new Text(title);
            if (font != null) {
                titleText.setFont(font);
            }
            titleText.setFontSize(20);
            titleText.setBold();

            Paragraph titleParagraph = new Paragraph(titleText);
            document.add(titleParagraph);

            // 正文内容（支持换行）
            Text bodyText = new Text(content);
            if (font != null) {
                bodyText.setFont(font);
            }
            bodyText.setFontSize(12);

            // 按换行符分段
            String[] lines = content.split("\n");
            for (String line : lines) {
                Text lineText = new Text(line);
                if (font != null) {
                    lineText.setFont(font);
                }
                lineText.setFontSize(12);
                Paragraph paragraph = new Paragraph(lineText);
                document.add(paragraph);
            }

            document.close();
            return "PDF generated successfully at: " + outputPath;
        } catch (Exception e) {
            log.error("Error generating PDF: {} at: {}", title, outputPath, e);
            return "Error generating PDF: " + e.getMessage();
        }
    }

    /**
     * 尝试加载中文字体（SimSun），失败返回 null 使用默认字体
     */
    private PdfFont loadChineseFont() {
        try {
            PdfFont font = PdfFontFactory.createFont(CHINESE_FONT_PATH,
                    "PdfEncodings.IDENTITY_H",
                    PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED);
            log.info("Loaded Chinese font: {}", CHINESE_FONT_PATH);
            return font;
        } catch (Exception e) {
            log.warn("Failed to load Chinese font: {}, will use default font", CHINESE_FONT_PATH);
            return null;
        }
    }
}
