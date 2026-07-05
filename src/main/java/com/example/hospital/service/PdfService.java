package com.example.hospital.service;

import com.example.hospital.model.Patient;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;

@Service
public class PdfService {

    public byte[] generateInvoice(Patient patient) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph("HOSPITAL MANAGEMENT SYSTEM - INVOICE"));
            document.add(new Paragraph("Patient ID: " + patient.getId()));
            document.add(new Paragraph("Patient Name: " + patient.getName()));
            document.add(new Paragraph("Email: " + patient.getEmail()));
            document.add(new Paragraph("Diagnosis: " + patient.getDisease()));
            document.add(new Paragraph("Pending Balance: INR " + patient.getPendingBill()));
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            return new byte[0];
        }
    }
}
