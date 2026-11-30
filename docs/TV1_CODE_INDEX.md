# Mục lục code Thành viên 1 (TV1)

**Muốn hiểu cách các file phối hợp:** đọc [Giải thích code TV1 theo toàn bộ luồng](TV1_GIAI_THICH_CODE.md).

Trang này là điểm mở nhanh cho phần **đăng ký, đăng nhập, hồ sơ, workspace, lời mời và quản trị người dùng**. Mở file này trong VS Code, bấm `Ctrl+Shift+V` để xem Markdown Preview, rồi bấm các liên kết bên dưới. Trong file Java, giữ `Ctrl` và bấm vào tên lớp/hàm để đi tiếp đến định nghĩa.

> Đường dẫn trong mục lục trỏ tới **file gốc**, không sao chép mã nguồn. Các file dùng chung được ghi rõ để bạn biết điểm giao với thành viên khác.

## Bắt đầu từ đâu?

| Muốn hiểu | Mở theo thứ tự |
|---|---|
| Đăng ký và xác minh email | [Form đăng ký](../src/main/resources/templates/auth/register.html) → [AuthController](../src/main/java/com/smartenvelope/controller/auth/AuthController.java) → [RegistrationEmailVerificationService](../src/main/java/com/smartenvelope/service/RegistrationEmailVerificationService.java) → [AuthService](../src/main/java/com/smartenvelope/service/AuthService.java) → [UserService](../src/main/java/com/smartenvelope/service/UserService.java) |
| Đăng nhập và phân quyền hệ thống | [Form đăng nhập](../src/main/resources/templates/auth/login.html) → [SecurityConfig](../src/main/java/com/smartenvelope/config/SecurityConfig.java) → [CustomUserDetailsService](../src/main/java/com/smartenvelope/service/CustomUserDetailsService.java) → [CurrentUserService](../src/main/java/com/smartenvelope/service/CurrentUserService.java) |
| Tạo và chọn quỹ | [Trang quỹ](../src/main/resources/templates/workspaces/index.html) → [WorkspaceController](../src/main/java/com/smartenvelope/controller/workspace/WorkspaceController.java) → [WorkspaceService](../src/main/java/com/smartenvelope/service/WorkspaceService.java) → [WorkspaceContextService](../src/main/java/com/smartenvelope/service/WorkspaceContextService.java) |
| Mời thành viên | [Chi tiết quỹ](../src/main/resources/templates/workspaces/detail.html) → [WorkspaceInvitationController](../src/main/java/com/smartenvelope/controller/workspace/WorkspaceInvitationController.java) → [WorkspaceInvitationService](../src/main/java/com/smartenvelope/service/WorkspaceInvitationService.java) |
| Hồ sơ và đổi email | [Trang hồ sơ](../src/main/resources/templates/profile/index.html) → [ProfileController](../src/main/java/com/smartenvelope/controller/user/ProfileController.java) → [ProfileService](../src/main/java/com/smartenvelope/service/ProfileService.java) / [ProfileEmailChangeService](../src/main/java/com/smartenvelope/service/ProfileEmailChangeService.java) |
| Email nhận thông báo | [Form đang dùng trong trang cảnh báo](../src/main/resources/templates/alert/list.html) → [NotificationEmailController](../src/main/java/com/smartenvelope/controller/user/NotificationEmailController.java) → [NotificationEmailVerificationService](../src/main/java/com/smartenvelope/service/NotificationEmailVerificationService.java) → [User](../src/main/java/com/smartenvelope/entity/User.java) |
| Quản trị tài khoản | [Trang admin người dùng](../src/main/resources/templates/admin/users.html) → [AdminUserController](../src/main/java/com/smartenvelope/controller/admin/AdminUserController.java) → [UserService](../src/main/java/com/smartenvelope/service/UserService.java) |

## Controller: URL vào ứng dụng

| File | Điểm cần mở |
|---|---|
| [AuthController.java](../src/main/java/com/smartenvelope/controller/auth/AuthController.java) | `GET /login`, `GET /register`, `POST /register/send-code`, `POST /register`, quên/đặt lại mật khẩu. `POST /login` do Spring Security xử lý trong `SecurityConfig`. |
| [ProfileController.java](../src/main/java/com/smartenvelope/controller/user/ProfileController.java) | `GET/POST /profile`, gửi mã và xác minh email mới. |
| [NotificationEmailController.java](../src/main/java/com/smartenvelope/controller/user/NotificationEmailController.java) | `GET /account/email` chuyển tới form trong `/alerts`; `POST /account/email/send-code` và `/verify` xử lý email nhận thông báo. |
| [WorkspaceController.java](../src/main/java/com/smartenvelope/controller/workspace/WorkspaceController.java) | Danh sách, tạo, xem, sửa, xóa/rời quỹ; đổi vai trò và xóa thành viên. |
| [WorkspaceContextController.java](../src/main/java/com/smartenvelope/controller/workspace/WorkspaceContextController.java) | `POST /workspace/switch`: chọn quỹ đang dùng trong session. |
| [WorkspaceInvitationController.java](../src/main/java/com/smartenvelope/controller/workspace/WorkspaceInvitationController.java) | Gửi/hủy lời mời, xem lời mời, chấp nhận bằng ID hoặc token, từ chối. |
| [AdminController.java](../src/main/java/com/smartenvelope/controller/admin/AdminController.java) | `GET /admin` chuyển sang `/admin/users`. |
| [AdminUserController.java](../src/main/java/com/smartenvelope/controller/admin/AdminUserController.java) | Tìm, xem chi tiết, khóa/mở khóa người dùng. |

## Service: quy tắc nghiệp vụ

| File | Việc chính |
|---|---|
| [AuthService.java](../src/main/java/com/smartenvelope/service/AuthService.java) | Chuyển lời gọi đăng ký sang `UserService`. |
| [RegistrationEmailVerificationService.java](../src/main/java/com/smartenvelope/service/RegistrationEmailVerificationService.java) | Mã 6 số, hash, hạn 10 phút, tối đa 5 lần thử, lưu trong HTTP session. |
| [UserService.java](../src/main/java/com/smartenvelope/service/UserService.java) | Đăng ký tạo `User` + quỹ cá nhân + membership `OWNER` + cài đặt; tìm kiếm và khóa/mở khóa tài khoản. |
| [CustomUserDetailsService.java](../src/main/java/com/smartenvelope/service/CustomUserDetailsService.java) | Nạp tài khoản từ DB cho Spring Security bằng email/username. |
| [CurrentUserService.java](../src/main/java/com/smartenvelope/service/CurrentUserService.java) | Lấy user/ID đang đăng nhập từ `SecurityContext`. |
| [ProfileService.java](../src/main/java/com/smartenvelope/service/ProfileService.java) | Sửa họ tên và số điện thoại. |
| [ProfileEmailChangeService.java](../src/main/java/com/smartenvelope/service/ProfileEmailChangeService.java) | Xác minh email mới rồi mới cập nhật `User.email`. |
| [PasswordResetService.java](../src/main/java/com/smartenvelope/service/PasswordResetService.java) | Gửi mã reset và mã hóa mật khẩu mới. |
| [WorkspaceContextService.java](../src/main/java/com/smartenvelope/service/WorkspaceContextService.java) | Kiểm tra membership, giữ quỹ hiện tại trong session, chọn quỹ mặc định khi cần. |
| [WorkspaceService.java](../src/main/java/com/smartenvelope/service/WorkspaceService.java) | Tạo/sửa/xóa quỹ, quản lý vai trò và thành viên. |
| [WorkspaceInvitationService.java](../src/main/java/com/smartenvelope/service/WorkspaceInvitationService.java) | Tạo lời mời có token, kiểm tra email/hạn, tạo membership khi chấp nhận. |
| [AdminService.java](../src/main/java/com/smartenvelope/service/AdminService.java) | Lớp chuyển tiếp; `AdminUserController` hiện gọi `UserService` trực tiếp. |

## Dữ liệu: DTO → Entity → Repository

| Nghiệp vụ | DTO/form | Entity/bảng | Repository |
|---|---|---|---|
| Người dùng | [RegisterRequest](../src/main/java/com/smartenvelope/dto/auth/RegisterRequest.java), [ProfileUpdateRequest](../src/main/java/com/smartenvelope/dto/user/ProfileUpdateRequest.java), [AdminUserResponse](../src/main/java/com/smartenvelope/dto/admin/AdminUserResponse.java) | [User](../src/main/java/com/smartenvelope/entity/User.java) → `users` | [UserRepository](../src/main/java/com/smartenvelope/repository/UserRepository.java) |
| Quỹ | [WorkspaceCreateRequest](../src/main/java/com/smartenvelope/dto/workspace/WorkspaceCreateRequest.java), [WorkspaceUpdateRequest](../src/main/java/com/smartenvelope/dto/workspace/WorkspaceUpdateRequest.java), [WorkspaceSummaryDTO](../src/main/java/com/smartenvelope/dto/workspace/WorkspaceSummaryDTO.java) | [Workspace](../src/main/java/com/smartenvelope/entity/Workspace.java) → `workspaces` | [WorkspaceRepository](../src/main/java/com/smartenvelope/repository/WorkspaceRepository.java) |
| Thành viên | [WorkspaceMemberDTO](../src/main/java/com/smartenvelope/dto/workspace/WorkspaceMemberDTO.java) | [Membership](../src/main/java/com/smartenvelope/entity/Membership.java) → `memberships` | [MembershipRepository](../src/main/java/com/smartenvelope/repository/MembershipRepository.java) |
| Lời mời | [WorkspaceInviteRequest](../src/main/java/com/smartenvelope/dto/workspace/WorkspaceInviteRequest.java) | [WorkspaceInvitation](../src/main/java/com/smartenvelope/entity/WorkspaceInvitation.java) → `workspace_invitations` | [WorkspaceInvitationRepository](../src/main/java/com/smartenvelope/repository/WorkspaceInvitationRepository.java) |

Hai tầng quyền cần nhớ: [Role](../src/main/java/com/smartenvelope/enums/Role.java) là `USER/ADMIN` trên toàn ứng dụng; [MemberRole](../src/main/java/com/smartenvelope/enums/MemberRole.java) là `OWNER/MANAGER/WRITER/VIEWER` trong từng quỹ. Xem thêm [UserStatus](../src/main/java/com/smartenvelope/enums/UserStatus.java), [MembershipStatus](../src/main/java/com/smartenvelope/enums/MembershipStatus.java) và [InvitationStatus](../src/main/java/com/smartenvelope/enums/InvitationStatus.java).

## Giao diện và file dùng chung

- Đăng nhập/đăng ký/reset: [login.html](../src/main/resources/templates/auth/login.html), [register.html](../src/main/resources/templates/auth/register.html), [password-reset.html](../src/main/resources/templates/auth/password-reset.html).
- Hồ sơ: [profile/index.html](../src/main/resources/templates/profile/index.html). [profile/notification-email.html](../src/main/resources/templates/profile/notification-email.html) là template email hiện chưa được controller render; form đang dùng nằm trong [alert/list.html](../src/main/resources/templates/alert/list.html).
- Quỹ/lời mời: [index.html](../src/main/resources/templates/workspaces/index.html), [create.html](../src/main/resources/templates/workspaces/create.html), [detail.html](../src/main/resources/templates/workspaces/detail.html), [invitations.html](../src/main/resources/templates/workspaces/invitations.html), [join.html](../src/main/resources/templates/workspaces/join.html).
- Quản trị: [admin/users.html](../src/main/resources/templates/admin/users.html), [admin/user-detail.html](../src/main/resources/templates/admin/user-detail.html).
- Bảo mật và dữ liệu chung cho mọi trang: [SecurityConfig](../src/main/java/com/smartenvelope/config/SecurityConfig.java), [NotificationEmailSuccessHandler](../src/main/java/com/smartenvelope/config/NotificationEmailSuccessHandler.java), [LoginRateLimitFilter](../src/main/java/com/smartenvelope/config/LoginRateLimitFilter.java), [GlobalModelAttributeAdvice](../src/main/java/com/smartenvelope/controller/advice/GlobalModelAttributeAdvice.java).
- Gửi email dùng chung với TV4: [EmailService](../src/main/java/com/smartenvelope/service/EmailService.java), [BrevoEmailClient](../src/main/java/com/smartenvelope/service/BrevoEmailClient.java). Cấu hình biến môi trường ở [application.properties](../src/main/resources/application.properties).
- Bảng gốc ở [V1 migration](../src/main/resources/db/migration/V1__create_core_tables.sql); bảng lời mời ở [V6 migration](../src/main/resources/db/migration/V6__create_workspace_invitations_table.sql).

## Khi Ctrl+Click không nhảy được

- `return "auth/login"` và `th:action="@{/register}"` là **chuỗi tên view/URL**, nên hãy mở template/controller từ mục lục này hoặc tìm URL bằng `Ctrl+Shift+F`.
- `findByEmail()`, `findByWorkspaceIdAndUserIdAndStatus()` là hàm Spring Data JPA sinh triển khai lúc chạy. Ctrl+Click tới **interface Repository** là đúng.
- Getter, setter và constructor do Lombok sinh có thể cần extension Java/Lombok trong VS Code để điều hướng và báo lỗi chính xác.

Kiểm tra luồng bằng các test liên quan: [AuthControllerTest](../src/test/java/com/smartenvelope/controller/auth/AuthControllerTest.java), [UserServiceTest](../src/test/java/com/smartenvelope/service/UserServiceTest.java), [WorkspaceServiceTest](../src/test/java/com/smartenvelope/service/WorkspaceServiceTest.java), [WorkspaceInvitationServiceTest](../src/test/java/com/smartenvelope/service/WorkspaceInvitationServiceTest.java), [AdminSecurityIntegrationTest](../src/test/java/com/smartenvelope/controller/admin/AdminSecurityIntegrationTest.java).
