package com.bib.assignment3;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.bib.assignment3.dto.EmployeeViewDto;
import com.bib.assignment3.dto.TaskImportSummary;
import com.bib.assignment3.model.Employee;
import com.bib.assignment3.model.PasswordResetOtp;
import com.bib.assignment3.model.Task;
import com.bib.assignment3.model.TaskImport;
import com.bib.assignment3.repo.EmployeeRepository;
import com.bib.assignment3.repo.PasswordResetOtpRepository;
import com.bib.assignment3.repo.TaskImportRepository;
import com.bib.assignment3.repo.TaskRepository;
import com.bib.assignment3.service.DepartmentService;
import com.bib.assignment3.service.EmployeeDetailsService;
import com.bib.assignment3.service.EmployeeService;
import com.bib.assignment3.service.PasswordResetService;
import com.bib.assignment3.service.TaskService;

@SpringBootTest
@AutoConfigureMockMvc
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
	private TaskRepository taskRepository;

	@Autowired
	private TaskImportRepository taskImportRepository;

	@Autowired
	private TaskService taskService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private EmployeeDetailsService employeeDetailsService;

	@Autowired
	private AuthenticationConfiguration authenticationConfiguration;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	@WithMockUser(username = "task-user@example.test", roles = "USER")
	void userCanOpenTaskCreateForm() throws Exception {
		mockMvc.perform(get("/tasks/new"))
				.andExpect(status().isOk())
				.andExpect(view().name("user/task-form"));
	}

	@Test
	@Transactional
	@WithMockUser(username = "task-list-user@example.test", roles = "USER")
	void userCanViewTheirTaskList() throws Exception {
		Employee user = new Employee();
		user.setName("Task list user");
		user.setEmail("task-list-user@example.test");
		user.setPassword(passwordEncoder.encode("initial-password"));
		user.setRole("User");
		employeeRepository.save(user);
		taskService.createTask(user.getEmail(), "Render task",
				java.time.LocalDate.parse("2026-12-01"), java.time.LocalDate.parse("2026-12-03"));
		TaskImport importedFile = new TaskImport();
		importedFile.setUser(user);
		importedFile.setFileName("visible-import.xlsx");
		importedFile.setImportedAt(Instant.now());
		importedFile.setTaskCount(1);
		importedFile.setWorkbookData(new byte[] {1});
		taskImportRepository.save(importedFile);

		mockMvc.perform(get("/tasks"))
				.andExpect(status().isOk())
				.andExpect(view().name("user/tasks"))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("<th>No</th>"))));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void adminCannotAccessUserTaskRoutes() throws Exception {
		mockMvc.perform(get("/tasks/new"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/access-denied"));
	}

	@Test
	@Transactional
	@WithMockUser(username = "reset-list-admin@example.test", roles = "ADMIN")
	void employeeListShowsResetActionForEveryRoleAndAlertsWhenDenied() throws Exception {
		Employee admin = createEmployee("Reset list admin", "reset-list-admin@example.test", "Admin");
		Employee manager = createEmployee("Reset list manager", "reset-list-manager@example.test", "Manager");
		Employee user = createEmployee("Reset list user", "reset-list-user@example.test", "User");
		employeeRepository.saveAll(List.of(admin, manager, user));
		entityManager.flush();

		MvcResult employeeList = mockMvc.perform(get("/employee"))
				.andExpect(status().isOk())
				.andReturn();
		String page = employeeList.getResponse().getContentAsString();
		assertTrue(page.contains("/employee/" + admin.getId() + "/reset-password"));
		assertTrue(page.contains("/employee/" + manager.getId() + "/reset-password"));
		assertTrue(page.contains("/employee/" + user.getId() + "/reset-password"));

		MvcResult deniedReset = mockMvc.perform(get("/employee/{id}/reset-password", manager.getId()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/employee"))
				.andReturn();
		mockMvc.perform(get("/employee").flashAttrs(deniedReset.getFlashMap()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("window.alert")))
				.andExpect(content().string(containsString("Admins can reset only")));
	}

	private Employee createEmployee(String name, String email, String role) {
		Employee employee = new Employee();
		employee.setName(name);
		employee.setEmail(email);
		employee.setPassword(passwordEncoder.encode("initial-password"));
		employee.setRole(role);
		return employee;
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

	@Test
	@Transactional
	void taskCrudIsPersistedAndScopedToTheOwningUser() {
		String suffix = UUID.randomUUID().toString();
		Employee owner = new Employee();
		owner.setName("Task owner");
		owner.setEmail("task-owner-" + suffix + "@example.test");
		owner.setPassword(passwordEncoder.encode("initial-password"));
		owner.setRole("User");
		employeeRepository.save(owner);

		Employee otherUser = new Employee();
		otherUser.setName("Other task user");
		otherUser.setEmail("other-task-user-" + suffix + "@example.test");
		otherUser.setPassword(passwordEncoder.encode("initial-password"));
		otherUser.setRole("User");
		employeeRepository.save(otherUser);
		entityManager.flush();
		entityManager.clear();

		UserDetails ownerLogin = employeeDetailsService.loadUserByUsername(owner.getEmail());
		assertTrue(ownerLogin.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority())));
		Task created = taskService.createTask(owner.getEmail(), "Initial task",
				java.time.LocalDate.parse("2026-12-01"), java.time.LocalDate.parse("2026-12-03"));
		entityManager.flush();
		entityManager.clear();

		assertEquals(1, taskService.findTasksForUser(owner.getEmail()).size());
		Task persisted = taskService.findTaskForUser(owner.getEmail(), created.getId());
		assertEquals("Initial task", persisted.getName());
		assertThrows(IllegalArgumentException.class,
				() -> taskService.findTaskForUser(otherUser.getEmail(), created.getId()));

		taskService.updateTask(owner.getEmail(), created.getId(), "Updated task",
				java.time.LocalDate.parse("2026-12-02"), java.time.LocalDate.parse("2026-12-04"));
		assertEquals("Updated task", taskRepository.findById(created.getId()).orElseThrow().getName());

		taskService.deleteTask(owner.getEmail(), created.getId());
		assertTrue(taskRepository.findById(created.getId()).isEmpty());
	}

	@Test
	@Transactional
	void importedWorkbookHistoryAndDownloadAreScopedToTheUploadingUser() throws Exception {
		String suffix = UUID.randomUUID().toString();
		Employee owner = new Employee();
		owner.setName("Import owner");
		owner.setEmail("import-owner-" + suffix + "@example.test");
		owner.setPassword(passwordEncoder.encode("initial-password"));
		owner.setRole("User");
		employeeRepository.save(owner);

		Employee otherUser = new Employee();
		otherUser.setName("Other import user");
		otherUser.setEmail("other-import-" + suffix + "@example.test");
		otherUser.setPassword(passwordEncoder.encode("initial-password"));
		otherUser.setRole("User");
		employeeRepository.save(otherUser);
		entityManager.flush();

		ByteArrayOutputStream workbookBytes = new ByteArrayOutputStream();
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Row header = workbook.createSheet("Tasks").createRow(0);
			header.createCell(0).setCellValue("ID");
			header.createCell(1).setCellValue("Name");
			header.createCell(2).setCellValue("Start Date");
			header.createCell(3).setCellValue("End Date");
			Row taskRow = workbook.getSheetAt(0).createRow(1);
			taskRow.createCell(1).setCellValue("Imported task");
			taskRow.createCell(2).setCellValue("2026-12-01");
			taskRow.createCell(3).setCellValue("2026-12-05");
			workbook.write(workbookBytes);
		}
		byte[] uploadedWorkbook = workbookBytes.toByteArray();

		assertEquals(1, taskService.importTasks(owner.getEmail(), "source.xlsx", uploadedWorkbook));
		List<TaskImportSummary> ownerImports = taskService.findImportsForUser(owner.getEmail());
		assertEquals(1, ownerImports.size());
		assertEquals("source.xlsx", ownerImports.get(0).fileName());
		assertEquals(1, ownerImports.get(0).taskCount());
		assertTrue(java.util.Arrays.equals(uploadedWorkbook,
				taskService.findImportForUser(owner.getEmail(), ownerImports.get(0).id()).workbookData()));
		assertTrue(taskService.findImportsForUser(otherUser.getEmail()).isEmpty());
		assertThrows(IllegalArgumentException.class,
				() -> taskService.findImportForUser(otherUser.getEmail(), ownerImports.get(0).id()));
	}

	@Test
	void importedWorkbookColumnSupportsFilesLargerThanMysqlTinyBlobLimit() {
		String columnType = jdbcTemplate.queryForObject(
				"SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS "
						+ "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'task_imports' "
						+ "AND COLUMN_NAME = 'workbook_data'",
				String.class);

		assertEquals("mediumblob", columnType);
	}
}
