package dev.al.internship.serviceImpl;

import dev.al.internship.entity.File;
import dev.al.internship.entity.FileVersion;
import dev.al.internship.repository.FileVersionRepository;
import dev.al.internship.service.FileVersionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class FileVersionServiceImpl implements FileVersionService {

    @Autowired
    private FileVersionRepository fileVersionRepository;

    //te ruaj ne file version te dhenat e nje file pra pak a shume si nej file por te ruaj dhe versionin
    //endra tha qe te ruhet deri ne 5 versione , pra ne momentin qe do krijohet nje version i 6 , te bej rearrange
    //version numbers
    @Override
   public  FileVersion createVersion(File file , String operationType){

        List<FileVersion> versionet = fileVersionRepository.findByFile_IdOrderByVersionNumberAsc(file.getId());
        FileVersion version = new FileVersion();

        version.setFile(file);
        version.setOperationType(operationType);
        version.setFilename(file.getFilename());
        version.setPath(file.getPath());
        version.setCreatedAt(LocalDateTime.now());
//logjika eshte qe te marr versionin e fundit nga databaza ne menyre qe kur te shtoj nje version te ri
        //ta shtoj me + 1
        int latestVersion = fileVersionRepository
                .findTopByFile_IdOrderByVersionNumberDesc(file.getId())
                .map(v -> v.getVersionNumber())
                .orElse(0);

        version.setVersionNumber(latestVersion + 1);

        return fileVersionRepository.save(version);
    }
}
