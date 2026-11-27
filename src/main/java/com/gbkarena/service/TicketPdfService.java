package com.gbkarena.service;

import com.gbkarena.model.Booking;
import com.gbkarena.model.Ticket;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

/**
 * Membuat file PDF e-ticket (satu halaman per tiket) di server Java dengan OpenPDF.
 * QR Code memakai payload yang sama dengan e-ticket di website (QrCodeService / ZXing).
 */
@Service
public class TicketPdfService {

    private static final Color NAVY = new Color(10, 21, 48);
    private static final Color BLUE = new Color(47, 128, 237);
    private static final Color MUTED = new Color(106, 120, 148);
    private static final Color GREEN = new Color(29, 138, 76);

    private final QrCodeService qrCodeService;
    private final FormatService fmt;
    private final VenueService venueService;

    public TicketPdfService(QrCodeService qrCodeService, FormatService fmt, VenueService venueService) {
        this.qrCodeService = qrCodeService;
        this.fmt = fmt;
        this.venueService = venueService;
    }

    public byte[] render(Booking booking) {
        if (!booking.isPaid()) throw new BookingException("E-ticket hanya tersedia untuk booking yang sudah dibayar.");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A5.rotate(), 28, 28, 28, 28);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            doc.addTitle("E-Ticket " + booking.getBookingCode());
            doc.addAuthor("GBK Arena Experience");
            doc.addSubject(booking.getEvent().getTitle());
            doc.open();
            int i = 0;
            for (Ticket t : booking.getTickets()) {
                if (i++ > 0) doc.newPage();
                drawTicket(doc, writer, booking, t, i, booking.getTickets().size());
            }
        } catch (DocumentException e) {
            throw new IllegalStateException("Gagal membuat PDF e-ticket", e);
        } finally {
            if (doc.isOpen()) doc.close();
        }
        return out.toByteArray();
    }

    private void drawTicket(Document doc, PdfWriter writer, Booking b, Ticket t, int index, int total) throws DocumentException {
        Rectangle page = doc.getPageSize();
        PdfContentByte canvas = writer.getDirectContentUnder();
        // pita warna kategori di kiri + latar header navy
        Color section = Color.decode(b.getSection().getColor());
        canvas.setColorFill(section);
        canvas.rectangle(0, 0, 10, page.getHeight());
        canvas.fill();
        canvas.setColorFill(NAVY);
        canvas.rectangle(10, page.getHeight() - 62, page.getWidth() - 10, 62);
        canvas.fill();

        Font brand = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, Color.WHITE);
        Font brandSub = FontFactory.getFont(FontFactory.HELVETICA, 7, new Color(94, 225, 255));
        Font status = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, new Color(166, 240, 196));
        Font label = FontFactory.getFont(FontFactory.HELVETICA, 7, MUTED);
        Font value = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, NAVY);
        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 17, NAVY);
        Font sub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, BLUE);
        Font small = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, MUTED);
        Font mono = FontFactory.getFont(FontFactory.COURIER_BOLD, 10, NAVY);

        // header
        PdfPTable head = new PdfPTable(new float[]{3, 2});
        head.setWidthPercentage(100);
        PdfPCell left = cell();
        left.addElement(new Paragraph("GBK ARENA", brand));
        left.addElement(new Paragraph("E X P E R I E N C E   ·   E-TICKET", brandSub));
        PdfPCell right = cell();
        Paragraph st = new Paragraph("LUNAS · " + t.getStatus(), status);
        st.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(st);
        Paragraph tn = new Paragraph("Tiket " + index + " / " + total, FontFactory.getFont(FontFactory.HELVETICA, 8, Color.WHITE));
        tn.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(tn);
        head.addCell(left);
        head.addCell(right);
        doc.add(head);
        doc.add(spacer(14));

        // isi: info kiri, QR kanan
        PdfPTable body = new PdfPTable(new float[]{3.1f, 1.4f});
        body.setWidthPercentage(100);

        PdfPCell info = cell();
        info.addElement(new Paragraph(b.getEvent().getType().getLabel().toUpperCase() + "  ·  STADION UTAMA GBK, JAKARTA", sub));
        Paragraph ev = new Paragraph(b.getEvent().getTitle(), title);
        ev.setSpacingAfter(8);
        info.addElement(ev);

        PdfPTable grid = new PdfPTable(4);
        grid.setWidthPercentage(100);
        addField(grid, "TANGGAL", fmt.date(b.getEvent().getEventDate()), label, value, 2);
        addField(grid, "WAKTU", fmt.time(b.getEvent().getEventDate()), label, value, 1);
        addField(grid, "KATEGORI", b.getSection().getName(), label, value, 1);
        addField(grid, "BLOK", t.getSeat().getBlockCode(), label, value, 1);
        addField(grid, "BARIS", t.getSeat().getRowLabel(), label, value, 1);
        addField(grid, "KURSI", String.valueOf(t.getSeat().getSeatNumber()), label, value, 1);
        addField(grid, "HARGA", fmt.rupiah(b.getPricePerTicket()), label, value, 1);
        addField(grid, "PEMEGANG", b.getUser() == null ? "-" : b.getUser().getFullName(), label, value, 2);
        addField(grid, "PINTU MASUK", b.getSection().getGateInfo() == null ? "-" : b.getSection().getGateInfo(), label, value, 2);
        info.addElement(grid);
        body.addCell(info);

        PdfPCell qrCell = cell();
        qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        try {
            Image qr = Image.getInstance(qrCodeService.png(t.getQrPayload(), 360));
            qr.scaleToFit(125, 125);
            qr.setAlignment(Element.ALIGN_CENTER);
            qrCell.addElement(qr);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Gagal memuat QR Code", e);
        }
        Paragraph num = new Paragraph(t.getTicketNumber(), mono);
        num.setAlignment(Element.ALIGN_CENTER);
        qrCell.addElement(num);
        Paragraph hint = new Paragraph("Tunjukkan QR ini di gerbang masuk", small);
        hint.setAlignment(Element.ALIGN_CENTER);
        qrCell.addElement(hint);
        body.addCell(qrCell);
        doc.add(body);

        // footer
        doc.add(spacer(10));
        PdfPTable foot = new PdfPTable(1);
        foot.setWidthPercentage(100);
        PdfPCell fc = cell();
        fc.setBorder(Rectangle.TOP);
        fc.setBorderColor(new Color(205, 214, 232));
        fc.setPaddingTop(6);
        Paragraph f1 = new Paragraph();
        f1.add(new Chunk("Kode booking " + b.getBookingCode() + "   ·   Status transaksi: ", small));
        f1.add(new Chunk(b.getStatus().name(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.5f, GREEN)));
        f1.add(new Chunk("   ·   Dibayar " + fmt.dateTime(b.getPaidAt()), small));
        fc.addElement(f1);
        fc.addElement(new Paragraph(venueService.info().address(), small));
        fc.addElement(new Paragraph("Tiket simulasi untuk tugas perkuliahan - bukan tiket resmi dan tidak berlaku untuk masuk stadion.", small));
        foot.addCell(fc);
        doc.add(foot);
    }

    private static void addField(PdfPTable grid, String label, String value, Font lf, Font vf, int colspan) {
        PdfPCell c = cell();
        c.setColspan(colspan);
        c.setPaddingBottom(7);
        c.addElement(new Paragraph(label, lf));
        c.addElement(new Paragraph(value, vf));
        grid.addCell(c);
    }

    private static PdfPCell cell() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        return c;
    }

    private static Paragraph spacer(float h) {
        Paragraph p = new Paragraph(" ");
        p.setLeading(h);
        return p;
    }
}
