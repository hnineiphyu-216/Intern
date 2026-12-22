package com.bib.assignment3;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.bib.assignment3.dto.EmployeeViewDto;
import com.bib.assignment3.model.Employee;
import com.bib.assignment3.model.PasswordResetOtp;
import com.bib.assignment3.repo.EmployeeRepository;
import com.bib.assignment3.repo.PasswordResetOtpRepository;
import com.bib.assignment3.service.DepartmentService;
import com.bib.assignment3.service.EmployeeDetailsService;
import com.bib.assignment3.service.EmployeeService;
import com.bib.assignment3.service.PasswordResetService;

@SpringBootTest
class Assignment3ApplicationTests {

	@Autowired
	private EmployeeRepository employeeRepository;

	@Autowired
	private DepartmentService departmentService;

	@Autowired
	private EmployeeService employeeService;

	@Autowired
	private PasswordResetService passwordResetService;

	@Autowired
	private PasswordResetOtpRepository passwordResetOtpRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private EmployeeDetailsService employeeDetailsService;

	@Autowired
	private AuthenticationConfiguration authenticationConfiguration;

	@Autowired
	private EntityManager entityManager;

	@Test
	void contextLoads() {
	}

	@Test
	void managerDashboardQueriesExecute() {
		List<Employee> managers = employeeRepository.findByRoleIgnoreCase("Manager");
		for (Employee manager : managers) {
			assertNotNull(departmentService.departmentsForManager(manager.getEmail()));
			List<EmployeeViewDto> members = employeeService.departmentMembersForManager(manager.getEmail());
			assertNotNull(members);
			for (EmployeeViewDto member : members) {
				assertEquals("Member", member.getRole());
				assertTrue(employeeService.canManagerResetDepartmentMember(manager.getEmail(), member.getId()));
			}
		}
	}

	@Test
	@Transactional
	void resetPasswordIsPersistedAndAcceptedByLoginService() {
		String suffix = UUID.randomUUID().toString();
		Employee admin = new Employee();
		admin.setName("Reset test admin");
		admin.setEmail("reset-admin-" + suffix + "@example.test");
		admin.setPassword(passwordEncoder.encode("old-admin-password"));
		admin.setRole("Admin");
		employeeRepository.save(admin);

		Employee manager = new Employee();
		manager.setName("Reset test manager");
		manager.setEmail("reset-manager-" + suffix + "@example.test");
		manager.setPassword(passwordEncoder.encode("old-manager-password"));
		manager.setRole("Manager");
		employeeRepository.save(manager);

		Employee member = new Employee();
		member.setName("Reset test member");
		member.setEmail("reset-member-" + suffix + "@example.test");
		member.setPassword(passwordEncoder.encode("old-member-password"));
		member.setRole("Member");
		employeeRepository.save(member);
		entityManager.flush();
		entityManager.clear();

		Employee persistedAdmin = employeeRepository.findByEmailIgnoreCase(admin.getEmail()).orElseThrow();
		Employee persistedMember = employeeRepository.findByEmailIgnoreCase(member.getEmail()).orElseThrow();
		PasswordResetOtp otp = new PasswordResetOtp();
		otp.setEmployeeId(persistedMember.getId());
		otp.setOtpHash(passwordEncoder.encode("123456"));
		otp.setExpiresAt(Instant.now().plusSeconds(600));
		passwordResetOtpRepository.save(otp);

		passwordResetService.resetPasswordWithOtp(
				persistedAdmin.getEmail(), persistedMember.getId(), "123456", "fresh-member-password");
		entityManager.flush();
		entityManager.clear();

		UserDetails loginDetails = employeeDetailsService.loadUserByUsername(persistedMember.getEmail());
		assertTrue(passwordEncoder.matches("fresh-member-password", loginDetails.getPassword()));
		assertTrue(loginDetails.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_MEMBER".equals(authority.getAuthority())));

		PasswordResetOtp adminOtp = new PasswordResetOtp();
		adminOtp.setEmployeeId(persistedAdmin.getId());
		adminOtp.setOtpHash(passwordEncoder.encode("654321"));
		adminOtp.setExpiresAt(Instant.now().plusSeconds(600));
		passwordResetOtpRepository.save(adminOtp);
		passwordResetService.resetPasswordWithOtp(
				persistedAdmin.getEmail(), persistedAdmin.getId(), "654321", "fresh-admin-password");
		entityManager.flush();
		entityManager.clear();

		UserDetails adminLoginDetails = employeeDetailsService.loadUserByUsername(persistedAdmin.getEmail());
		assertTrue(passwordEncoder.matches("fresh-admin-password", adminLoginDetails.getPassword()));
		assertTrue(adminLoginDetails.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
		authenticationConfiguration.getAuthenticationManager().authenticate(
				UsernamePasswordAuthenticationToken.unauthenticated(
						persistedAdmin.getEmail(), "fresh-admin-password"));

		PasswordResetOtp managerOtp = new PasswordResetOtp();
		managerOtp.setEmployeeId(manager.getId());
		managerOtp.setOtpHash(passwordEncoder.encode("987654"));
		managerOtp.setExpiresAt(Instant.now().plusSeconds(600));
		passwordResetOtpRepository.save(managerOtp);
		passwordResetService.resetManagerPasswordWithOtp(
				manager.getEmail(), manager.getId(), "987654", "fresh-manager-password");
		entityManager.flush();
		entityManager.clear();

		UserDetails managerLoginDetails = employeeDetailsService.loadUserByUsername(manager.getEmail());
		assertTrue(passwordEncoder.matches("fresh-manager-password", managerLoginDetails.getPassword()));
		assertTrue(managerLoginDetails.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_MANAGER".equals(authority.getAuthority())));
		authenticationConfiguration.getAuthenticationManager().authenticate(
				UsernamePasswordAuthenticationToken.unauthenticated(
						manager.getEmail(), "fresh-manager-password"));
	}
}
