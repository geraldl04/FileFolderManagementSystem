package dev.al.internship.service;

import dev.al.internship.entity.File;
import org.springframework.web.multipart.MultipartFile;

public interface EmailService {

    void sendEmail(String subject, String text);

    void sendEmail(String to, String subject, String text);

    void sendEmailWithAttachment(String to, String subject, String text , String pathAttachment , String fileName);

}
