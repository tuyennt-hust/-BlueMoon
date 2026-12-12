package com.example.demo.service;

import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.stream.IntStream;

@Service
public class OTPService {
    private static final Duration OTP_WINDOW = Duration.ofMinutes(5);
    private static final int SEND_LIMIT = 3;

    private final UserRepository userRepository;
    private final ResidentRepository residentRepository;
    private final MailService mailService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final Cache<String, String> otpCache;
    private final Cache<String, Integer> attemptOtpCache;
    private final Object[] locks = IntStream.range(0, 64).mapToObj(index -> new Object()).toArray();

    @Autowired
    public OTPService(UserRepository userRepository, ResidentRepository residentRepository, MailService mailService) {
        this(userRepository, residentRepository, mailService, Ticker.systemTicker());
    }

    OTPService(UserRepository userRepository, ResidentRepository residentRepository, MailService mailService, Ticker ticker) {
        this.userRepository = userRepository;
        this.residentRepository = residentRepository;
        this.mailService = mailService;
        otpCache = Caffeine.newBuilder().ticker(ticker).expireAfterWrite(OTP_WINDOW).maximumSize(1000).build();
        attemptOtpCache = Caffeine.newBuilder().ticker(ticker).expireAfterWrite(OTP_WINDOW).maximumSize(1000).build();
    }

    public void sendGmailAuthentication(String email) {
        send(registrationKey(email), email);
    }

    public boolean sendResetPasswordOTP(String username) {
        User user = findAccount(username);
        String email = accountEmail(user);
        if (email == null) return false;
        send(resetKey(user, email), email);
        return true;
    }

    public boolean completeRegistration(String email, String otp, Runnable createAccount) {
        return verifyAndConsume(registrationKey(email), otp, createAccount);
    }

    public boolean verifyOTPAndChangePassword(String username, String email, String otp, String newPassword) {
        User user = findAccount(username);
        String registeredEmail = accountEmail(user);
        if (registeredEmail == null || email == null || !normalize(registeredEmail).equals(normalize(email))
                || newPassword == null || newPassword.isBlank()) {
            return false;
        }
        return verifyAndConsume(resetKey(user, registeredEmail), otp, () -> {
            user.setPassword(passwordEncoder.encode(newPassword));
            userRepository.save(user);
        });
    }

    private void send(String key, String recipient) {
        synchronized (lockFor(key)) {
            Integer attempts = attemptOtpCache.getIfPresent(key);
            if (attempts != null && attempts >= SEND_LIMIT) throw new ResendLimitException();

            attemptOtpCache.put(key, attempts == null ? 1 : attempts + 1);
            String otp = mailService.generateOTP();
            String hash = passwordEncoder.encode(otp);
            mailService.sendOTP(recipient, otp);
            otpCache.put(key, hash);
        }
    }

    private boolean verifyAndConsume(String key, String otp, Runnable onVerified) {
        synchronized (lockFor(key)) {
            String hash = otpCache.getIfPresent(key);
            if (hash == null || otp == null || !passwordEncoder.matches(otp, hash)) return false;

            onVerified.run();
            otpCache.invalidate(key);
            return true;
        }
    }

    private User findAccount(String username) {
        return username == null || username.isBlank() ? null : userRepository.findByName(username);
    }

    private String accountEmail(User user) {
        if (user == null || user.getResidentId() == null) return null;
        return residentRepository.findById(user.getResidentId()).map(Resident::getEmail)
                .filter(email -> !email.isBlank()).orElse(null);
    }

    private static String registrationKey(String email) {
        return "registration:" + normalize(email);
    }

    private static String resetKey(User user, String email) {
        return "reset:" + user.getId() + ":" + normalize(email);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private Object lockFor(String key) {
        return locks[Math.floorMod(key.hashCode(), locks.length)];
    }

    public static final class ResendLimitException extends RuntimeException {
        public ResendLimitException() {
            super("Bạn đã yêu cầu quá nhiều lần. Vui lòng thử lại sau 5 phút.");
        }
    }
}
