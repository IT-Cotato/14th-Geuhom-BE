package com.homerun.domain.user.service;

import com.homerun.domain.user.entity.OnboardingStep;
import com.homerun.domain.user.entity.User;
import com.homerun.domain.user.repository.UserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    /** 회원이 없으면 빈 값 */
    public Optional<OnboardingStep> findOnboardingStep(Long userId) {
        return userRepository.findById(userId).map(User::getOnboardingStep);
    }
}
