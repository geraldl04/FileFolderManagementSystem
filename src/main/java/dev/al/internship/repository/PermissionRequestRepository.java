package dev.al.internship.repository;

import dev.al.internship.entity.ApiResponse;
import dev.al.internship.entity.PermissionRequest;
import dev.al.internship.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.ResponseEntity;

import java.security.Permission;
import java.util.List;
import java.util.Optional;

public interface PermissionRequestRepository extends JpaRepository<PermissionRequest, Long> {


    Optional<PermissionRequest> findByDerguesiAndTargetIdAndTargetTypeAndStatus
            (User derguesi, Long targetId, String targetType, PermissionRequest.Status status);

    List<PermissionRequest> findByDerguesi(User derguesi);

    List<PermissionRequest> findByOwner(User owner);

    List<PermissionRequest> findByParentRequest(PermissionRequest parentRequest);

    List<PermissionRequest> findByOwnerAndStatus(User pronari, PermissionRequest.Status status);

    boolean existsByDerguesiAndTargetIdAndTargetTypeAndStatus(User user, Long targetId, String targetType, PermissionRequest.Status status);
}
