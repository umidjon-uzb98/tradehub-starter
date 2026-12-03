package uz.tradehub.tradehubstarter.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.tradehub.tradehubstarter.auth.dto.LoginRequest;
import uz.tradehub.tradehubstarter.auth.dto.LoginResponse;
import uz.tradehub.tradehubstarter.auth.dto.RegisterRequest;
import uz.tradehub.tradehubstarter.exception.UserAlreadyExistsException;
import uz.tradehub.tradehubstarter.security.JwtService;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

@RequiredArgsConstructor
@Service
public class AuthService {
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;


    @Transactional
    public void register(RegisterRequest request) {
        boolean existsByUsername = userRepository.existsByUsername(request.username());
        if (existsByUsername) throw new UserAlreadyExistsException("Username already exists");

        User user = new User(
                request.username(),
                passwordEncoder.encode(request.password()),
                Role.CUSTOMER
        );

        userRepository.save(user);
    }

    public Authentication authenticate(LoginRequest request) {
        UsernamePasswordAuthenticationToken usernamePasswordAuthenticationToken =
                new UsernamePasswordAuthenticationToken(request.username(), request.password());
        return authenticationManager.authenticate(usernamePasswordAuthenticationToken);
    }

    public LoginResponse login(LoginRequest request) {
        Authentication authenticate = authenticate(request);
        String token = jwtService.generateToken(authenticate);

        return new LoginResponse(token, "Bearer", 900);
    }
}
