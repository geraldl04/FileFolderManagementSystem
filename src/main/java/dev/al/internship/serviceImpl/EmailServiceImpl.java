package dev.al.internship.serviceImpl;


import dev.al.internship.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.InputStreamSource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;

@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;

    //dergim i thjeshte email duke perdorur mail sender
    @Override
    public void sendEmail( String subject, String text) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom("geraldlita17@gmail.com");
        message.setTo("geraldlita17@gmail.com");
        message.setSubject(subject);
        message.setText(text);

        mailSender.send(message);

    }
    //kte ta bej pak me vone qe kur te shkarkoje nje user nje file
    //file i shkarkuar ti dergohet adminit qe ky user eshte shkarkuar
    @Override
    public void sendEmailWithAttachment(String to, String subject, String text, String pathToAttachment , String fileName) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            //ta bej true multipart file
            MimeMessageHelper helper = new MimeMessageHelper(message, true);

            helper.setFrom("geraldlita17@gmail.com");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text);
//pointon te nje file ne system file
            FileSystemResource file
                    = new FileSystemResource(new File(pathToAttachment));
            helper.addAttachment(fileName , file);

            mailSender.send(message);
        } catch (MessagingException e) {
            throw new RuntimeException("Nuk u dergua dot email me attachment  " + e.getMessage());
        }
    }

    @Override
    public void sendEmail(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom("geraldlita17@gmail.com");
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);

        mailSender.send(message);
    }
}
