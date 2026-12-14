package com.lms.lms_backend.user;

import com.lms.lms_backend.ExceptionHandler.ResourceNotFoundException;
import com.lms.lms_backend.user.dto.UserDetailsFetcher;
import com.lms.lms_backend.user.dto.UserRequest;
import com.lms.lms_backend.user.dto.UserResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserAdminServiceImp Unit Tests")
class UserAdminServiceImpTest {

    @Mock
    private UserRepository repository;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserAdminServiceImp service;

    @Nested
    @DisplayName("findAllWithRole")
    class FindAllWithRoleTests {

        @Test
        @DisplayName("Should return mapped user responses when users exist for the given role")
        void shouldReturnMappedUserResponsesWhenUsersExistForRole() {
            // Arrange
            Role role = Role.LECTURER;
            UserDetailsFetcher mockProjection = mock(UserDetailsFetcher.class);
            UserResponse expectedResponse = UserResponse.builder()
                    .id(UUID.randomUUID())
                    .firstname("Jane")
                    .lastname("Doe")
                    .email("jane.doe@lms.com")
                    .build();
            when(repository.findByRoleAndIsActiveTrue(role)).thenReturn(List.of(mockProjection));
            when(userMapper.mapToAssignmentResponse(mockProjection)).thenReturn(expectedResponse);

            // Act
            List<UserResponse> actualResponses = service.findAllWithRole(role);

            // Assert
            assertNotNull(actualResponses);
            assertEquals(1, actualResponses.size());
            assertEquals(expectedResponse, actualResponses.getFirst());

            verify(repository, times(1)).findByRoleAndIsActiveTrue(role);
            verify(userMapper, times(1)).mapToAssignmentResponse(mockProjection);
            verifyNoMoreInteractions(repository, userMapper);
        }

        @Test
        @DisplayName("Should return empty list when no active users are found for the given role")
        void shouldReturnEmptyListWhenNoUsersFoundForRole() {
            // Arrange
            Role role = Role.ADMIN;
            when(repository.findByRoleAndIsActiveTrue(role)).thenReturn(Collections.emptyList());

            // Act
            List<UserResponse> actualResponses = service.findAllWithRole(role);

            // Assert
            assertNotNull(actualResponses);
            assertTrue(actualResponses.isEmpty());

            verify(repository, times(1)).findByRoleAndIsActiveTrue(role);
            verifyNoInteractions(userMapper);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when role is null")
        void shouldThrowIllegalArgumentExceptionWhenRoleIsNull() {
            // Arrange
            Role nullRole = null;

            // Act & Assert
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> service.findAllWithRole(nullRole)
            );

            assertEquals("Role cannot be null", exception.getMessage());
            verifyNoInteractions(repository, userMapper);
        }
    }

    @Nested
    @DisplayName("assignRole")
    class AssignRoleTests {

        @Test
        @DisplayName("Should update user role and save entity when user exists")
        void shouldUpdateRoleAndSaveUserWhenUserExists() {
            // Arrange
            UUID userId = UUID.randomUUID();
            Role previousRole = Role.STUDENT;
            Role newRole = Role.LECTURER;

            User existingUser = User.builder()
                    .id(userId)
                    .email("lecturer@lms.com")
                    .role(previousRole)
                    .isActive(true)
                    .build();

            when(repository.findByIdAndIsActiveTrue(userId)).thenReturn(Optional.of(existingUser));

            // Act
            service.assignRole(userId, newRole);

            // Assert
            ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
            verify(repository, times(1)).findByIdAndIsActiveTrue(userId);
            verify(repository, times(1)).save(userCaptor.capture());

            User savedUser = userCaptor.getValue();
            assertNotNull(savedUser);
            assertEquals(userId, savedUser.getId());
            assertEquals(newRole, savedUser.getRole());
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("Should throw RuntimeException and never save when user ID is not found")
        void shouldThrowRuntimeExceptionWhenUserNotFoundForRoleAssignment() {
            // Arrange
            UUID nonExistentUserId = UUID.randomUUID();
            Role newRole = Role.ADMIN;

            when(repository.findByIdAndIsActiveTrue(nonExistentUserId)).thenReturn(Optional.empty());

            // Act & Assert
            RuntimeException exception = assertThrows(
                    RuntimeException.class,
                    () -> service.assignRole(nonExistentUserId, newRole)
            );

            assertEquals("User not found with id: " + nonExistentUserId, exception.getMessage());
            verify(repository, times(1)).findByIdAndIsActiveTrue(nonExistentUserId);
            verify(repository, never()).save(any(User.class));
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    @DisplayName("getActiveUserEntity")
    class GetActiveUserEntityTests {

        @Test
        @DisplayName("Should return active User entity when user exists with matching ID")
        void shouldReturnActiveUserEntityWhenUserExists() {
            // Arrange
            UUID userId = UUID.randomUUID();
            User expectedUser = User.builder()
                    .id(userId)
                    .email("active.user@lms.com")
                    .isActive(true)
                    .build();

            when(repository.findByIdAndIsActiveTrue(userId)).thenReturn(Optional.of(expectedUser));

            // Act
            User actualUser = service.getActiveUserEntity(userId);

            // Assert
            assertNotNull(actualUser);
            assertEquals(expectedUser, actualUser);
            verify(repository, times(1)).findByIdAndIsActiveTrue(userId);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when active user does not exist")
        void shouldThrowResourceNotFoundExceptionWhenActiveUserDoesNotExist() {
            // Arrange
            UUID missingUserId = UUID.randomUUID();
            when(repository.findByIdAndIsActiveTrue(missingUserId)).thenReturn(Optional.empty());

            // Act & Assert
            ResourceNotFoundException exception = assertThrows(
                    ResourceNotFoundException.class,
                    () -> service.getActiveUserEntity(missingUserId)
            );

            assertEquals("User not found with id: " + missingUserId, exception.getMessage());
            verify(repository, times(1)).findByIdAndIsActiveTrue(missingUserId);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    @DisplayName("getActiveLecturerEntity")
    class GetActiveLecturerEntityTests {

        @Test
        @DisplayName("Should return User entity when active user has LECTURER role")
        void shouldReturnUserEntityWhenActiveLecturerExists() {
            // Arrange
            UUID lecturerId = UUID.randomUUID();
            User expectedLecturer = User.builder()
                    .id(lecturerId)
                    .email("lecturer@lms.com")
                    .role(Role.LECTURER)
                    .isActive(true)
                    .build();

            when(repository.findByIdAndRoleAndIsActiveTrue(lecturerId, Role.LECTURER))
                    .thenReturn(Optional.of(expectedLecturer));

            // Act
            User actualLecturer = service.getActiveLecturerEntity(lecturerId);

            // Assert
            assertNotNull(actualLecturer);
            assertEquals(expectedLecturer, actualLecturer);
            assertEquals(Role.LECTURER, actualLecturer.getRole());
            verify(repository, times(1)).findByIdAndRoleAndIsActiveTrue(lecturerId, Role.LECTURER);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when lecturer does not exist or is inactive")
        void shouldThrowResourceNotFoundExceptionWhenLecturerDoesNotExistOrInactive() {
            // Arrange
            UUID nonLecturerId = UUID.randomUUID();
            when(repository.findByIdAndRoleAndIsActiveTrue(nonLecturerId, Role.LECTURER))
                    .thenReturn(Optional.empty());

            // Act & Assert
            ResourceNotFoundException exception = assertThrows(
                    ResourceNotFoundException.class,
                    () -> service.getActiveLecturerEntity(nonLecturerId)
            );

            assertEquals("User not found or is not a LECTURER with id: " + nonLecturerId, exception.getMessage());
            verify(repository, times(1)).findByIdAndRoleAndIsActiveTrue(nonLecturerId, Role.LECTURER);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    @DisplayName("getUserByEmail")
    class GetUserByEmailTests {

        @Test
        @DisplayName("Should return active User entity when matching email exists")
        void shouldReturnActiveUserEntityWhenEmailMatches() {
            // Arrange
            String email = "student@lms.com";
            User expectedUser = User.builder()
                    .id(UUID.randomUUID())
                    .email(email)
                    .isActive(true)
                    .build();

            when(repository.findByEmailAndIsActiveTrue(email, User.class)).thenReturn(Optional.of(expectedUser));

            // Act
            User actualUser = service.getUserByEmail(email);

            // Assert
            assertNotNull(actualUser);
            assertEquals(expectedUser, actualUser);
            assertEquals(email, actualUser.getEmail());
            verify(repository, times(1)).findByEmailAndIsActiveTrue(email, User.class);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when no active user has the given email")
        void shouldThrowResourceNotFoundExceptionWhenEmailNotFound() {
            // Arrange
            String missingEmail = "unknown@lms.com";
            when(repository.findByEmailAndIsActiveTrue(missingEmail, User.class)).thenReturn(Optional.empty());

            // Act & Assert
            ResourceNotFoundException exception = assertThrows(
                    ResourceNotFoundException.class,
                    () -> service.getUserByEmail(missingEmail)
            );

            assertEquals("User not found with email: " + missingEmail, exception.getMessage());
            verify(repository, times(1)).findByEmailAndIsActiveTrue(missingEmail, User.class);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    @DisplayName("findUserByEmail")
    class FindUserByEmailTests {

        @Test
        @DisplayName("Should return mapped UserResponse when projection matches email in UserRequest")
        void shouldReturnMappedUserResponseWhenUserRequestMatchesEmail() {
            // Arrange
            String email = "admin@lms.com";
            UserRequest request = new UserRequest();
            request.setEmail(email);

            UserDetailsFetcher mockProjection = mock(UserDetailsFetcher.class);
            UserResponse expectedResponse = UserResponse.builder()
                    .id(UUID.randomUUID())
                    .firstname("Admin")
                    .lastname("User")
                    .email(email)
                    .build();

            when(repository.findByEmailAndIsActiveTrue(email, UserDetailsFetcher.class))
                    .thenReturn(Optional.of(mockProjection));
            when(userMapper.mapToAssignmentResponse(mockProjection)).thenReturn(expectedResponse);

            // Act
            UserResponse actualResponse = service.findUserByEmail(request);

            // Assert
            assertNotNull(actualResponse);
            assertEquals(expectedResponse, actualResponse);
            assertEquals("Admin", actualResponse.getFirstname());
            assertEquals("User", actualResponse.getLastname());
            assertEquals(email, actualResponse.getEmail());

            verify(repository, times(1)).findByEmailAndIsActiveTrue(email, UserDetailsFetcher.class);
            verify(userMapper, times(1)).mapToAssignmentResponse(mockProjection);
            verifyNoMoreInteractions(repository, userMapper);
        }

        @Test
        @DisplayName("Should throw RuntimeException when projection lookup fails for email in UserRequest")
        void shouldThrowRuntimeExceptionWhenUserRequestEmailNotFound() {
            // Arrange
            String email = "absent@lms.com";
            UserRequest request = new UserRequest();
            request.setEmail(email);

            when(repository.findByEmailAndIsActiveTrue(email, UserDetailsFetcher.class))
                    .thenReturn(Optional.empty());

            // Act & Assert
            RuntimeException exception = assertThrows(
                    RuntimeException.class,
                    () -> service.findUserByEmail(request)
            );

            assertEquals("User not found with id: " + email, exception.getMessage());
            verify(repository, times(1)).findByEmailAndIsActiveTrue(email, UserDetailsFetcher.class);
            verifyNoInteractions(userMapper);
            verifyNoMoreInteractions(repository);
        }
    }
}