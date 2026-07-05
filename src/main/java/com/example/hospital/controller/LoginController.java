package com.example.hospital.controller;

import com.example.hospital.model.Admin;
import com.example.hospital.model.Patient;
import com.example.hospital.model.History;
import com.example.hospital.repository.AdminRepository;
import com.example.hospital.repository.PatientRepository;
import com.example.hospital.repository.HistoryRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

@Controller
public class LoginController {

    @Autowired
    private PatientRepository patientRepo;

    @Autowired
    private AdminRepository adminRepo;

    @Autowired
    private HistoryRepository historyRepo;

    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    @GetMapping("/")
    public String landing(HttpSession session) {
        if (session.getAttribute("patient") != null) {
            return "redirect:/patient/dashboard";
        }
        if (session.getAttribute("admin") != null) {
            return "redirect:/admin/dashboard";
        }
        return "index";
    }

    @GetMapping("/login")
    public String showLogin(HttpSession session) {
        if (session.getAttribute("patient") != null) {
            return "redirect:/patient/dashboard";
        }
        if (session.getAttribute("admin") != null) {
            return "redirect:/admin/dashboard";
        }
        return "login";
    }

    @PostMapping("/login")
    public String handleLogin(
            @RequestParam String username,
            @RequestParam String password,
            @RequestParam String role,
            HttpSession session,
            Model model) {

        if ("Admin".equalsIgnoreCase(role)) {
            Optional<Admin> adminOpt = adminRepo.findAll().stream()
                    .filter(a -> username.equals(a.getUsername()) && password.equals(a.getPassword()))
                    .findFirst();

            if (adminOpt.isPresent()) {
                session.setAttribute("admin", adminOpt.get());
                historyRepo.save(new History("Admin logged in: " + username, LocalDateTime.now().format(formatter)));
                return "redirect:/admin/dashboard";
            }
        } else if ("Patient".equalsIgnoreCase(role)) {
            Optional<Patient> patientOpt = patientRepo.findAll().stream()
                    .filter(p -> username.equals(p.getUsername()) && password.equals(p.getPassword()))
                    .findFirst();

            if (patientOpt.isPresent()) {
                session.setAttribute("patient", patientOpt.get());
                historyRepo.save(new History("Patient logged in: " + username, LocalDateTime.now().format(formatter)));
                return "redirect:/patient/dashboard";
            }
        }

        model.addAttribute("error", "Invalid username, password, or role.");
        return "login";
    }

    @PostMapping("/signup")
    public String handleSignup(
            @RequestParam String name,
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String role,
            Model model) {

        // Check if username already exists
        boolean adminExists = adminRepo.findAll().stream().anyMatch(a -> username.equals(a.getUsername()));
        boolean patientExists = patientRepo.findAll().stream().anyMatch(p -> username.equals(p.getUsername()));

        if (adminExists || patientExists) {
            model.addAttribute("signupError", "Username is already taken.");
            return "index";
        }

        String now = LocalDateTime.now().format(formatter);
        if ("Admin".equalsIgnoreCase(role)) {
            Admin admin = new Admin();
            admin.setName(name);
            admin.setUsername(username);
            admin.setEmail(email);
            admin.setPassword(password);
            adminRepo.save(admin);
            historyRepo.save(new History("Admin self Created: " + username, now));
        } else {
            Patient patient = new Patient();
            patient.setName(name);
            patient.setUsername(username);
            patient.setEmail(email);
            patient.setPassword(password);
            patient.setAge(25); // Default age
            patient.setDisease("General Checkup"); // Default disease
            patient.setPendingBill(500.00); // Default registration/consultation fee
            patientRepo.save(patient);
            historyRepo.save(new History("User self Created: " + username, now));
        }

        return "redirect:/login?signupSuccess";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        Admin admin = (Admin) session.getAttribute("admin");
        Patient patient = (Patient) session.getAttribute("patient");
        String now = LocalDateTime.now().format(formatter);

        if (admin != null) {
            historyRepo.save(new History("Admin logged out: " + admin.getUsername(), now));
        } else if (patient != null) {
            historyRepo.save(new History("Patient logged out: " + patient.getUsername(), now));
        }

        session.invalidate();
        return "redirect:/login";
    }
}
