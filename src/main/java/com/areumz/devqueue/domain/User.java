package com.areumz.devqueue.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_username", columnNames = "username"),
        @UniqueConstraint(name = "uk_user_google_sub", columnNames = "google_sub"),
        @UniqueConstraint(name = "uk_user_verified_email", columnNames = "verified_email")})
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;
    private String password;
    private String nickname;
    private LocalDate lastPopupDate;

    @Enumerated(EnumType.STRING)
    private Role role;

    private String roleDetail;

    private String email;

    private boolean emailVerified;

    /** Google 고유 번호. 연결하지 않았으면 null */
    @Column(name = "google_sub")
    private String googleSub;

    /** 인증된 이메일만 담는다. 유니크 제약용(NULL은 여러 개 허용). emailVerified와 항상 같이 바뀐다. */
    @Column(name = "verified_email")
    private String verifiedEmail;

    protected User() {
    }

    public User(String username, String password, String nickname,
                Role role, String roleDetail) {
        this(username, password, nickname, role, roleDetail, null);
    }

    public User(String username, String password, String nickname,
                Role role, String roleDetail, String email) {
        this.username = username;
        this.password = password;
        this.nickname = nickname;
        this.role = role;
        this.roleDetail = roleDetail;
        this.email = email;
    }

    /** Google로 처음 가입: 비밀번호·직종 없음, 이메일은 인증된 상태 */
    public static User fromGoogle(String username, String nickname, String email, String googleSub) {
        User user = new User(username, null, nickname, null, null, email);
        user.verifyEmail();
        user.linkGoogle(googleSub);
        return user;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getNickname() {
        return nickname;
    }

    public Role getRole() {
        return role;
    }

    public String getRoleDetail() {
        return roleDetail;
    }

    public String getEmail() {
        return email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public String getGoogleSub() {
        return googleSub;
    }

    public String getVerifiedEmail() {
        return verifiedEmail;
    }

    public boolean hasPassword() {
        return password != null;
    }

    public void linkGoogle(String googleSub) {
        this.googleSub = googleSub;
    }

    public void verifyEmail() {
        if (this.email == null) {
            throw new IllegalStateException("인증할 이메일이 없습니다.");
        }
        this.emailVerified = true;
        this.verifiedEmail = this.email;
    }

    public LocalDate getLastPopupDate() {
        return lastPopupDate;
    }

    public void updatePopupDate(LocalDate date) {
        this.lastPopupDate = date;
    }

    /** 이메일이 바뀌었으면 true return. 그때는 인증 상태도 되돌림(새 이메일은 아직 인증 전 상태). */
    public boolean updateProfile(String nickname, Role role, String roleDetail, String email) {
        boolean emailChanged = !Objects.equals(this.email, email);
        this.nickname = nickname;
        this.role = role;
        this.roleDetail = roleDetail;
        this.email = email;
        if (emailChanged) {
            this.emailVerified = false;
            this.verifiedEmail = null;
        }
        return emailChanged;
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }
}
