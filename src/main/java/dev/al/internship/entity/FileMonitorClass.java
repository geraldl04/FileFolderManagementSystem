package dev.al.internship.entity;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;

@Component
public class FileMonitorClass {

//po krijoj nje logger qe eshte si nje note-taker , shkruan loge dukle perfshire kohen , levelin : error warn info
    //mesazhet etj
    private static final Logger logger = LoggerFactory.getLogger(FileMonitorClass.class);

    @Autowired
    private FileStorageProperties fileStorageProperties;

    //do nise ateher kur aplikacioni te kete mbaruar kompilimin dhe po ekzekutohet
    @EventListener(ApplicationReadyEvent.class)
    public void startMonitoring() {
        logger.info("Duke nisur verifikimn e fileve");
//te krijoj nje thread qe te mos me nderhyje ne aplikacion por te behet run ne backround
        //duke qene se perdore nje watch service derisa te kete nje ndryshim ne file , po te ekzekutohet ne
        //threadin kryesor aplikacioni nuk do funksionoje as controllerat as asgje sepse do prese per ndryshim
        //duke perdorur nje thread te ri , app mund te vazhdoje normalisht
        new Thread(() -> {
            try {
                Path folderPath = Paths.get(fileStorageProperties.getRootPath()).toAbsolutePath().normalize();
                logger.info("DUke monitoruar folderin : {}", folderPath);

//watch service eshte nje api e perodur per monitorimin e ndryshimeve ne direktori
                WatchService watchService = FileSystems.getDefault().newWatchService();
                folderPath.register(
                        watchService,
                        StandardWatchEventKinds.ENTRY_CREATE,
                        StandardWatchEventKinds.ENTRY_DELETE,
                        //triggered kur nje entry fshiheht behet move ose rename
                        StandardWatchEventKinds.ENTRY_MODIFY
                );

//kjo klase perfaqeson "registartion to watch a path"  , kthehet nje instance e saj nga
//watch service kur regjistrojme nje direktori dhe kur "pyesim " watch service nese ndonje nga eventet ka ndodhur

                WatchKey key;
                while ((key = watchService.take()) != null) {
                    //key.poll kthen nje liste eventesh qe kane ndodhur
                    for (WatchEvent<?> event : key.pollEvents()) {
                        logger.info("Tipi i eventit : {}. File qe po ndryshohet : {}", event.kind(), event.context());
                    }
                    //duhet te thirret reset ne menyre qe te kape evente te tjera qe do thote qe watch key hiqet
                    //nga queue e watch service sa here qe kthehet nga nje poll ose take
                    key.reset();
                }

            } catch (IOException | InterruptedException e) {
                logger.error(" U hodh nje exception gjate monitorimit ", e);
            }
        }).start();
    }


}
