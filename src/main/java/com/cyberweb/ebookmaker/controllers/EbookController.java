package com.cyberweb.ebookmaker.controllers;


import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import com.cyberweb.ebookmaker.models.Ebook;
import com.cyberweb.ebookmaker.models.User;
import com.cyberweb.ebookmaker.repositories.EbookRepository;
import com.itextpdf.io.image.ImageData;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


//import com.itextpdf.layout.property.UnitValue;
//import com.itextpdf.layout.property.TextAlignment;

import jakarta.servlet.http.HttpSession;

@Controller
public class EbookController {

    @Autowired
    private EbookRepository ebookRepo;

    @GetMapping("/")
    public String home() {
        return "index"; // You can replace this with a landing page or redirect
    }

    @GetMapping("/editor")
    public String editor(Model model, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/signin";

        model.addAttribute("ebook", new Ebook());
        return "editor";
    }

    @PostMapping("/save")
    public String saveEbook(@ModelAttribute Ebook ebook,
                            @RequestParam("imageFile") MultipartFile imageFile,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/signin";

        ebook.setUser(user);

        if (!imageFile.isEmpty()) {
            try {
                String uploadDir = "uploads/";
                String filename = System.currentTimeMillis() + "_" + imageFile.getOriginalFilename();
                Path uploadPath = Paths.get(uploadDir);
                if (!Files.exists(uploadPath)) {
                    Files.createDirectories(uploadPath);
                }
                Path filePath = uploadPath.resolve(filename);
                Files.copy(imageFile.getInputStream(), filePath);
                ebook.setImagePath("/" + uploadDir + filename);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        ebookRepo.save(ebook);

        // ✅ Use flash attribute
        redirectAttributes.addFlashAttribute("message", "eBook saved successfully!");

        return "redirect:/dashboard";
    }

    
    @GetMapping("/view/{id}")
    public String viewEbook(@PathVariable Long id, Model model, Principal principal) {
        Ebook ebook = ebookRepo.findById(id).orElse(null);

        if (principal != null) {
            // Enforce ownership
            if (ebook == null || !ebook.getUser().getEmail().equals(principal.getName())) {
                return "redirect:/dashboard?error=Unauthorized";
            }
        }

        if (ebook == null) {
            return "redirect:/dashboard?error=NotFound";
        }

        model.addAttribute("ebook", ebook);
        return "view";
    }
    
    @GetMapping("/editor/{id}")
    public String editEbook(@PathVariable Long id, Model model, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/signin";

        Ebook ebook = ebookRepo.findById(id)
            .filter(e -> e.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> new IllegalArgumentException("Invalid ebook ID"));

        model.addAttribute("ebook", ebook);
        return "update"; // Not "editor" anymore
    }
    
    @PostMapping("/update/{id}")
    public String updateEbook(@PathVariable Long id,
                              @ModelAttribute Ebook updatedEbook,
                              @RequestParam("imageFile") MultipartFile imageFile,
                              HttpSession session,
                              Model model,RedirectAttributes redirectAttributes) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/signin";

        Ebook existing = ebookRepo.findById(id)
            .filter(e -> e.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> new IllegalArgumentException("Invalid ebook ID"));

        existing.setTitle(updatedEbook.getTitle());
        existing.setContent(updatedEbook.getContent());

        if (!imageFile.isEmpty()) {
            try {
                String uploadDir = "uploads/";
                String filename = System.currentTimeMillis() + "_" + imageFile.getOriginalFilename();
                Path uploadPath = Paths.get(uploadDir);
                if (!Files.exists(uploadPath)) Files.createDirectories(uploadPath);
                Files.copy(imageFile.getInputStream(), uploadPath.resolve(filename));
                existing.setImagePath("/" + uploadDir + filename);
            } catch (IOException e) {
                e.printStackTrace();
                model.addAttribute("error", "Image update failed.");
            }
        }

        ebookRepo.save(existing);
     // ✅ Use flash attribute
        redirectAttributes.addFlashAttribute("message", "eBook updated successfully!");

        return "redirect:/dashboard";
    }




    @GetMapping("/delete/{id}")
    public String deleteEbook(@PathVariable Long id, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/signin";

        Ebook ebook = ebookRepo.findById(id)
            .filter(e -> e.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> new IllegalArgumentException("Invalid ebook ID"));

        ebookRepo.delete(ebook);
        return "redirect:/dashboard";
    }



    @GetMapping("/export/{id}")
    public ResponseEntity<byte[]> exportEbook(@PathVariable Long id, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Ebook ebook = ebookRepo.findById(id)
            .filter(e -> e.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> new IllegalArgumentException("Invalid ebook ID"));

        byte[] pdfBytes;
        try {
            pdfBytes = generatePdfFromEbook(ebook);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + ebook.getTitle() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

//helper method
    public byte[] generatePdfFromEbook(Ebook ebook) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdfDoc = new PdfDocument(writer);
        Document document = new Document(pdfDoc);

        // Add Title
        Paragraph title = new Paragraph(ebook.getTitle())
                .setFont(PdfFontFactory.createFont())
                .setFontSize(20)
                .setBold()
                .setFontColor(ColorConstants.BLUE)
                //.setTextAlignment(TextAlignment.CENTER)
                .setMarginBottom(20);
        document.add(title);

        // Add Image if exists
        if (ebook.getImagePath() != null && !ebook.getImagePath().isEmpty()) {
            try {
                // Assuming imagePath is a URL path like /uploads/filename.jpg served by Spring static resources
                String baseUrl = "http://localhost:8080";  // Adjust if deployed somewhere else
                String fullImageUrl = baseUrl + ebook.getImagePath();
                ImageData imageData = ImageDataFactory.create(new URL(fullImageUrl));
                Image pdfImage = new Image(imageData)
                        //.scaleToFit(UnitValue.createPercentValue(80), 300)
                        //.setHorizontalAlignment(com.itextpdf.layout.property.HorizontalAlignment.CENTER)
                        .setMarginBottom(20);
                document.add(pdfImage);
            } catch (Exception e) {
                // Ignore image if fails to load
            }
        }

        // Add Content with line breaks preserved
        String content = ebook.getContent();
        String[] paragraphs = content.split("\r?\n");
        for (String para : paragraphs) {
            Paragraph p = new Paragraph(para)
                    .setFont(PdfFontFactory.createFont())
                    .setFontSize(12)
                    .setMarginBottom(10);
            document.add(p);
        }

        document.close();
        return baos.toByteArray();
    }

    
}
