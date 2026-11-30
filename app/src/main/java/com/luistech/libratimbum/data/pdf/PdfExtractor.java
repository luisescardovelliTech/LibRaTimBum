package com.luistech.libratimbum.data.pdf;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import com.luistech.libratimbum.ai.rag.TextChunker;
import com.tom_roush.pdfbox.io.MemoryUsageSetting;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation;
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException;
import com.tom_roush.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

// Lê o texto e os dados do PDF
public class PdfExtractor {
    private static final long MAX_MAIN_MEMORY = 32L * 1024 * 1024;
    private static final int COVER_WIDTH = 360;

    public interface Progress {
        void onPage(int page, int total);
    }

    public static class Result {
        public final List<TextChunker.Page> pages = new ArrayList<>();
        public int pageCount;
        public String title;
        public String author;
        public String subject;
        public int letters;
    }

    public static class PdfException extends Exception {
        public PdfException(String message) {
            super(message);
        }
    }

    public Result extract(File file, Progress progress) throws PdfException {
        try (PDDocument doc = PDDocument.load(file, MemoryUsageSetting.setupMixed(MAX_MAIN_MEMORY))) {
            Result r = new Result();
            r.pageCount = doc.getNumberOfPages();
            PDDocumentInformation info = doc.getDocumentInformation();
            if (info != null) {
                r.title = blankToNull(info.getTitle());
                r.author = blankToNull(info.getAuthor());
                r.subject = blankToNull(info.getSubject());
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setLineSeparator("\n");
            stripper.setParagraphEnd("\n\n");
            for (int p = 1; p <= r.pageCount; p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String text = stripper.getText(doc);
                r.pages.add(new TextChunker.Page(p, text));
                for (int i = 0; i < text.length(); i++) if (Character.isLetter(text.charAt(i))) r.letters++;
                progress.onPage(p, r.pageCount);
            }
            return r;
        } catch (InvalidPasswordException e) {
            throw new PdfException("Este PDF é protegido por senha. Remova a senha e importe de novo.");
        } catch (IOException e) {
            throw new PdfException("Não consegui ler este PDF. Ele pode estar corrompido.");
        } catch (OutOfMemoryError e) {
            throw new PdfException("Este PDF é grande demais para a memória do aparelho.");
        }
    }

    // PDF só com imagens?
    public static boolean looksScanned(Result r) {
        return r.letters < Math.max(200, r.pageCount * 40);
    }

    // Gera a capa
    public boolean renderCover(File pdf, File out) {
        try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(fd)) {
            if (renderer.getPageCount() == 0) return false;
            try (PdfRenderer.Page page = renderer.openPage(0)) {
                int height = Math.max(1, Math.round(COVER_WIDTH * page.getHeight() / (float) page.getWidth()));
                Bitmap bmp = Bitmap.createBitmap(COVER_WIDTH, Math.min(height, COVER_WIDTH * 2), Bitmap.Config.ARGB_8888);
                bmp.eraseColor(Color.WHITE);
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                try (OutputStream os = new FileOutputStream(out)) {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, os);
                }
                bmp.recycle();
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }
}
