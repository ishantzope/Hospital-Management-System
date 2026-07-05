package com.example.hospital.controller;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.hospital.model.Appointment;
import com.example.hospital.model.Doctor;
import com.example.hospital.model.History;
import com.example.hospital.model.MedicalHistory;
import com.example.hospital.model.Patient;
import com.example.hospital.repository.AppointmentRepository;
import com.example.hospital.repository.DoctorRepository;
import com.example.hospital.repository.HistoryRepository;
import com.example.hospital.repository.MedicalHistoryRepository;
import com.example.hospital.repository.PatientRepository;
import com.example.hospital.service.NotificationService;
import com.example.hospital.service.PdfService;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/patient")
public class PatientController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private PdfService pdfService;

    @Autowired
    private PatientRepository patientRepo;

    @Autowired
    private AppointmentRepository appointmentRepo;

    @Autowired
    private DoctorRepository doctorRepo;

    @Autowired
    private MedicalHistoryRepository medicalHistoryRepo;

    @Autowired
    private HistoryRepository historyRepo;

    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        Patient patient = (Patient) session.getAttribute("patient");
        if (patient == null) {
            return "redirect:/login";
        }

        
        Optional<Patient> freshPatientOpt = patientRepo.findById(patient.getId());
        if (freshPatientOpt.isEmpty()) {
            session.invalidate();
            return "redirect:/login";
        }
        Patient freshPatient = freshPatientOpt.get();
        session.setAttribute("patient", freshPatient);

        
        if (doctorRepo.count() == 0) {
            String[] names = {"Dr. Ramesh Kumar", "Dr. Anita Sharma", "Dr. Vikram Patel", "Dr. Sneha Reddy"};
            String[] specs = {"Cardiology", "Pediatrics", "Orthopedics", "General Medicine"};
            for (int i = 0; i < names.length; i++) {
                Doctor doc = new Doctor();
                doc.setName(names[i]);
                doc.setSpecialization(specs[i]);
                doctorRepo.save(doc);
            }
        }


        List<Doctor> doctors = doctorRepo.findAll();

        List<MedicalHistory> medicalHistories = medicalHistoryRepo.findAll().stream()
                .filter(h -> freshPatient.getId().equals(h.getPatientId()))
                .toList();


        List<Appointment> appointments = appointmentRepo.findAll().stream()
                .filter(a -> freshPatient.getId().equals(a.getPatientId()))
                .toList();

        model.addAttribute("patient", freshPatient);
        model.addAttribute("doctors", doctors);
        model.addAttribute("histories", medicalHistories);
        model.addAttribute("appointments", appointments);

        return "patient";
    }

    @PostMapping("/bookAppointment")
    public String bookAppointment(
            @RequestParam String doctorName,
            @RequestParam String appointmentDate,
            HttpSession session) {

        Patient patient = (Patient) session.getAttribute("patient");
        if (patient == null) {
            return "redirect:/login";
        }

        Appointment app = new Appointment();
        app.setPatientId(patient.getId());
        app.setPatientName(patient.getName());
        app.setDoctorName(doctorName);
        app.setAppointmentDate(appointmentDate);
        appointmentRepo.save(app);


        Patient freshPatient = patientRepo.findById(patient.getId()).get();
        freshPatient.setPendingBill(freshPatient.getPendingBill() + 250.00);
        patientRepo.save(freshPatient);


        String now = LocalDateTime.now().format(formatter);
        historyRepo.save(new History("Appointment booked with " + doctorName + " by " + patient.getUsername(), now));
        notificationService.sendNotification("Appointment booked with " + doctorName + " by " + patient.getUsername());

        return "redirect:/patient/dashboard?appointmentSuccess";
    }

    @PostMapping("/payBill")
    public String payBill(@RequestParam double amount, HttpSession session) {
        Patient patient = (Patient) session.getAttribute("patient");
        if (patient == null) {
            return "redirect:/login";
        }

        Patient freshPatient = patientRepo.findById(patient.getId()).get();
        double currentBill = freshPatient.getPendingBill();
        freshPatient.setPendingBill(Math.max(0, currentBill - amount));
        patientRepo.save(freshPatient);


        String now = LocalDateTime.now().format(formatter);
        historyRepo.save(new History("User paid ₹" + String.format("%.2f", amount) + " towards bill : " + patient.getUsername(), now));
        notificationService.sendNotification("User " + patient.getUsername() + " paid ₹" + String.format("%.2f", amount));

        return "redirect:/patient/dashboard?paymentSuccess";
    }

    @PostMapping("/updateProfile")
    public String updateProfile(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam int age,
            @RequestParam String disease,
            HttpSession session) {

        Patient patient = (Patient) session.getAttribute("patient");
        if (patient == null) {
            return "redirect:/login";
        }

        Patient freshPatient = patientRepo.findById(patient.getId()).get();
        

        String now = LocalDateTime.now().format(formatter);
        if (!freshPatient.getEmail().equals(email)) {
            historyRepo.save(new History("User changed Email from " + freshPatient.getEmail() + " to " + email, now));
        }
        if (!freshPatient.getPassword().equals(password)) {
            historyRepo.save(new History("User changed Password : " + patient.getUsername(), now));
        }

        freshPatient.setName(name);
        freshPatient.setEmail(email);
        freshPatient.setPassword(password);
        freshPatient.setAge(age);
        freshPatient.setDisease(disease);
        patientRepo.save(freshPatient);
        notificationService.sendNotification("User profile updated: " + freshPatient.getUsername());

        return "redirect:/patient/dashboard?profileSuccess";
    }

    @GetMapping("/invoice/download")
    public ResponseEntity<byte[]> downloadInvoice(HttpSession session) {
        Patient patient = (Patient) session.getAttribute("patient");
        if (patient == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Patient freshPatient = patientRepo.findById(patient.getId()).get();
        byte[] pdf = pdfService.generateInvoice(freshPatient);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=invoice.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
