package dev.al.internship.service;

import dev.al.internship.dtos.PermissionDto;
import org.springframework.http.ResponseEntity;

public interface PermissionService {

    ResponseEntity<?> requestPermission(PermissionDto dto);
    ResponseEntity<?> handlePermissions(Long id, String action);
    ResponseEntity<?> getMyRequests();
    ResponseEntity<?> getPermissionsToHandle();


}
