package com.campusResolve;

import com.jayway.jsonpath.JsonPath;
import com.campusResolve.entity.Category;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.Location;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.LocationType;
import com.campusResolve.enums.ComplaintStatus;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.StudentCategory;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.DepartmentRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.ComplaintStatusHistoryRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.JWTService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:campusresolve;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"app.student-initial-password=TestStudentPassword@123",
		"app.jwt.secret=test-only-jwt-secret-with-at-least-32-characters"
})
@AutoConfigureMockMvc
class CampusResolveApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private DepartmentRepository departmentRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private LocationRepository locationRepository;

	@Autowired
	private ComplaintRepository complaintRepository;

	@Autowired
	private ComplaintStatusHistoryRepository complaintHistoryRepository;

	@Autowired
	private JWTService jwtService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void contextLoads() {
	}

	@Test
	@Transactional
	void complaintCanBeLoadedForUpdateByNumericId() {
		Complaint complaint = assignedTestComplaint("locked-id");

		assertTrue(complaintRepository.findByIdForUpdate(complaint.getId()).isPresent());
	}

	@Test
	void missingAttachmentFileReturnsBadRequestInsteadOfInternalServerError() throws Exception {
		Complaint complaint = assignedTestComplaint("missing");
		String token = login(complaint.getSubmittedBy().getEmail(), "accessToken");

		mockMvc.perform(multipart("/api/v1/complaints/" + complaint.getId() + "/attachments")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	@Test
	void loggedInProfilesIncludeStudentCampusAndSupervisorDepartment() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Department department = departmentRepository.save(new Department(
				"Profile Department " + suffix, "P" + suffix.toUpperCase(), false));
		Location campus = locationRepository.save(new Location(
				"Profile Campus " + suffix, LocationType.CAMPUS, null));
		String password = "ProfilePassword@123";

		String studentEmail = "profile-student-" + suffix + "@campus.test";
		User student = new User("Profile Student", studentEmail,
				passwordEncoder.encode(password), Role.USER);
		student.setCollegeId("S-" + suffix);
		student.setCampus(campus);
		userRepository.save(student);

		String supervisorEmail = "profile-supervisor-" + suffix + "@campus.test";
		User supervisor = new User("Profile Supervisor", supervisorEmail,
				passwordEncoder.encode(password), Role.SUPERVISOR);
		supervisor.setCampus(campus);
		supervisor.setDepartment(department);
		userRepository.save(supervisor);

		String studentToken = login(studentEmail, password, "accessToken");
		mockMvc.perform(get("/api/v1/auth/me")
						.header("Authorization", "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value("Profile Student"))
				.andExpect(jsonPath("$.data.collegeId").value(student.getCollegeId()))
				.andExpect(jsonPath("$.data.campusId").value(campus.getId()))
				.andExpect(jsonPath("$.data.campusName").value(campus.getName()))
				.andExpect(jsonPath("$.data.departmentId")
						.value(org.hamcrest.Matchers.nullValue()));

		mockMvc.perform(put("/api/v1/auth/profile")
						.header("Authorization", "Bearer " + studentToken)
						.contentType(APPLICATION_JSON)
						.content("{\"branch\":\"Computer Science\",\"yearOfStudy\":\"Second Year\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.branch").value("Computer Science"))
				.andExpect(jsonPath("$.data.yearOfStudy").value("Second Year"));

		mockMvc.perform(get("/api/v1/auth/me")
						.header("Authorization", "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.branch").value("Computer Science"))
				.andExpect(jsonPath("$.data.yearOfStudy").value("Second Year"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"" + studentEmail
								+ "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.user.branch").value("Computer Science"))
				.andExpect(jsonPath("$.data.user.yearOfStudy").value("Second Year"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"" + supervisorEmail
								+ "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.user.departmentId").value(department.getId()))
				.andExpect(jsonPath("$.data.user.departmentName").value(department.getName()));

		String supervisorToken = login(supervisorEmail, password, "accessToken");
		mockMvc.perform(get("/api/v1/auth/me")
						.header("Authorization", "Bearer " + supervisorToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.role").value("SUPERVISOR"))
				.andExpect(jsonPath("$.data.departmentId").value(department.getId()))
				.andExpect(jsonPath("$.data.departmentName").value(department.getName()))
				.andExpect(jsonPath("$.data.availableForAssignment").value(true));

		mockMvc.perform(put("/api/v1/auth/profile")
						.header("Authorization", "Bearer " + supervisorToken)
						.contentType(APPLICATION_JSON)
						.content("{\"branch\":\"Computer Science\",\"yearOfStudy\":\"Second Year\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void publicHealthAndRoadmapCatalogRoutesAreAvailable() throws Exception {
		mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/departments/1/categories")).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/locations/campuses"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].name", hasItems("SISTec-E", "SISTec-R")))
				.andExpect(jsonPath("$.data[*].name", not(hasItem("Main Campus"))));
		Location sistecE = locationRepository.findByTypeAndActiveTrue(LocationType.CAMPUS).stream()
				.filter(location -> location.getName().equals("SISTec-E"))
				.findFirst()
				.orElseThrow();
		mockMvc.perform(get("/api/v1/locations").param("parentId", sistecE.getId().toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].name", hasItems(
						"Pharmacy Block", "Ground", "Swimming Pool", "Food Stall",
						"Football Ground", "Basketball Court")));
	}

	@Test
	void adminApiRequiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/admin/dashboard")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/admin/complaints/at-risk")).andExpect(status().isUnauthorized());
	}

	@Test
	void refreshEndpointRotatesRefreshTokens() throws Exception {
		String oldRefreshToken = login("student@campus.test", "refreshToken");
		assertFalse(oldRefreshToken.isBlank());

		String refreshResponse = mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(APPLICATION_JSON)
						.content("{\"refreshToken\":\"" + oldRefreshToken + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String newRefreshToken = JsonPath.read(refreshResponse, "$.data.refreshToken");
		assertNotEquals(oldRefreshToken, newRefreshToken);

		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(APPLICATION_JSON)
						.content("{\"refreshToken\":\"" + oldRefreshToken + "\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void superAdminApiAllowsOnlySuperAdmins() throws Exception {
		String userToken = login("student@campus.test", "accessToken");
		mockMvc.perform(get("/api/v1/super-admin/users")
						.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden());

		String superAdminToken = login("superadmin@campus.test", "accessToken");
		mockMvc.perform(get("/api/v1/super-admin/users")
						.header("Authorization", "Bearer " + superAdminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true));
	}

	@Test
	void superAdminAnalyticsReturnsAggregatesAndRejectsInvalidDateRanges() throws Exception {
		String userToken = login("student@campus.test", "accessToken");
		mockMvc.perform(get("/api/v1/super-admin/analytics")
						.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden());

		String superAdminToken = login("superadmin@campus.test", "accessToken");
		mockMvc.perform(get("/api/v1/super-admin/analytics")
						.header("Authorization", "Bearer " + superAdminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.startDate").isNotEmpty())
				.andExpect(jsonPath("$.data.endDate").isNotEmpty())
				.andExpect(jsonPath("$.data.totalComplaints").isNumber())
				.andExpect(jsonPath("$.data.statusCounts").isArray())
				.andExpect(jsonPath("$.data.priorityCounts").isArray())
				.andExpect(jsonPath("$.data.categoryCounts").isArray())
				.andExpect(jsonPath("$.data.departmentBreaches").isArray())
				.andExpect(jsonPath("$.data.monthlyTrend").isArray())
				.andExpect(jsonPath("$.data.reviewMetrics.confirmedMisuseComplaints").isNumber());

		mockMvc.perform(get("/api/v1/super-admin/analytics")
						.header("Authorization", "Bearer " + superAdminToken)
						.param("startDate", "2090-01-01")
						.param("endDate", "2090-01-01"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.totalComplaints").value(0));

		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		mockMvc.perform(get("/api/v1/super-admin/analytics")
						.header("Authorization", "Bearer " + superAdminToken)
						.param("startDate", today.toString())
						.param("endDate", today.minusDays(1).toString()))
				.andExpect(status().isBadRequest());
	}

	@Test
	void superAdminCanFilterComplaintsAndAnalyticsByDepartment() throws Exception {
		Complaint complaint = assignedTestComplaint("department-filter");
		Long departmentId = complaint.getDepartment().getId();
		String superAdminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(get("/api/v1/super-admin/complaints")
						.header("Authorization", "Bearer " + superAdminToken)
						.param("departmentId", departmentId.toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.totalElements").value(1))
				.andExpect(jsonPath("$.data.items[0].complaint.trackingId")
						.value(complaint.getTrackingId()))
				.andExpect(jsonPath("$.data.items[0].complaint.assigneeName").value("Test Supervisor"))
				.andExpect(jsonPath("$.data.items[0].complainant.name").value("Test Student"));

		mockMvc.perform(get("/api/v1/super-admin/analytics")
						.header("Authorization", "Bearer " + superAdminToken)
						.param("departmentId", departmentId.toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.totalComplaints").value(1))
				.andExpect(jsonPath("$.data.departmentBreaches.length()").value(1))
				.andExpect(jsonPath("$.data.departmentBreaches[0].departmentId").value(departmentId));
	}

	@Test
	void complaintRouteChoiceSeparatesSubmittersHodFromCategorySupervisor() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
		Department studentDepartment = departmentRepository.save(new Department(
				"Student HOD Department " + suffix, "SH" + suffix, false));
		Department categoryDepartment = departmentRepository.save(new Department(
				"Category Supervisor Department " + suffix, "CS" + suffix, true));
		Category category = categoryRepository.save(new Category(
				"General Category " + suffix, categoryDepartment, Priority.MEDIUM, false, false));

		User hod = new User("Department HOD " + suffix, "hod-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("DepartmentHod@123"), Role.ADMIN);
		hod.setDepartment(studentDepartment);
		hod = userRepository.save(hod);
		studentDepartment.setDefaultResponsibleAdmin(hod);
		departmentRepository.save(studentDepartment);

		String superAdminToken = login("superadmin@campus.test", "accessToken");
		mockMvc.perform(post("/api/v1/super-admin/users")
						.header("Authorization", "Bearer " + superAdminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"name\":\"Duplicate HOD\",\"email\":\"duplicate-hod-"
								+ suffix.toLowerCase() + "@campus.test\","
								+ "\"password\":\"DuplicateHod@123\",\"role\":\"ADMIN\","
								+ "\"departmentId\":" + studentDepartment.getId() + "}"))
				.andExpect(status().isOk());

		User supervisor = new User("Category Supervisor " + suffix,
				"category-supervisor-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("CategorySupervisor@123"), Role.SUPERVISOR);
		supervisor.setDepartment(categoryDepartment);
		supervisor = userRepository.save(supervisor);

		User student = new User("Department Student " + suffix,
				"department-student-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("DepartmentStudent@123"), Role.USER);
		student.setDepartment(studentDepartment);
		student.setEmailVerified(true);
		userRepository.save(student);
		String studentToken = login(student.getEmail(), "DepartmentStudent@123", "accessToken");
		mockMvc.perform(post("/api/v1/complaints")
						.header("Authorization", "Bearer " + studentToken)
						.contentType(APPLICATION_JSON)
						.content("{\"title\":\"Department issue\",\"description\":\"Needs attention\","
								+ "\"categoryId\":" + category.getId()
								+ ",\"locationId\":null,\"busNumber\":null,\"route\":null,"
								+ "\"stop\":null,\"priority\":\"MEDIUM\",\"shared\":false,"
								+ "\"routingType\":\"DEPARTMENT_HOD\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.status").value("ASSIGNED"))
				.andExpect(jsonPath("$.data.routingType").value("DEPARTMENT_HOD"))
				.andExpect(jsonPath("$.data.departmentId").value(studentDepartment.getId()))
				.andExpect(jsonPath("$.data.assigneeId").value(hod.getId()))
				.andExpect(jsonPath("$.data.assigneeName").value(hod.getName()))
				.andExpect(jsonPath("$.data.assigneeRole").value("ADMIN"));

		User faculty = new User("Department Faculty " + suffix,
				"department-faculty-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("DepartmentFaculty@123"), Role.USER);
		faculty.setDepartment(studentDepartment);
		faculty.setEmailVerified(true);
		userRepository.save(faculty);
		String facultyToken = login(faculty.getEmail(), "DepartmentFaculty@123", "accessToken");
		mockMvc.perform(post("/api/v1/complaints")
						.header("Authorization", "Bearer " + facultyToken)
						.contentType(APPLICATION_JSON)
						.content("{\"title\":\"Faculty HOD issue\",\"description\":\"Needs review\","
								+ "\"categoryId\":" + category.getId()
								+ ",\"locationId\":null,\"busNumber\":null,\"route\":null,"
								+ "\"stop\":null,\"priority\":\"MEDIUM\",\"shared\":false,"
								+ "\"routingType\":\"DEPARTMENT_HOD\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.departmentId").value(studentDepartment.getId()))
				.andExpect(jsonPath("$.data.assigneeId").value(hod.getId()));

		mockMvc.perform(post("/api/v1/complaints")
						.header("Authorization", "Bearer " + studentToken)
						.contentType(APPLICATION_JSON)
						.content("{\"title\":\"Mess issue\","
								+ "\"description\":\"Needs a supervisor\","
								+ "\"categoryId\":" + category.getId()
								+ ",\"locationId\":null,\"busNumber\":null,\"route\":null,"
								+ "\"stop\":null,\"priority\":\"MEDIUM\",\"shared\":false}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.status").value("ASSIGNED"))
				.andExpect(jsonPath("$.data.routingType").value("SUPERVISOR"))
				.andExpect(jsonPath("$.data.departmentId").value(categoryDepartment.getId()))
				.andExpect(jsonPath("$.data.assigneeId").value(supervisor.getId()))
				.andExpect(jsonPath("$.data.assigneeRole").value("SUPERVISOR"));
	}

	@Test
	void deletingUserDisablesAccountAndUnassignsComplaintsWithoutDeletingHistory() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Department department = departmentRepository.save(new Department(
				"Delete Department " + suffix, "D" + suffix.toUpperCase(), false));
		User target = new User("Target Supervisor", "delete-" + suffix + "@campus.test",
				passwordEncoder.encode("TargetPassword@123"), Role.SUPERVISOR);
		target.setDepartment(department);
		target = userRepository.save(target);
		Complaint complaint = assignedTestComplaint("delete");
		complaint.setAssignedSupervisor(target);
		complaint = complaintRepository.save(complaint);

		String token = login("superadmin@campus.test", "accessToken");
		mockMvc.perform(delete("/api/v1/super-admin/users/" + target.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		assertTrue(userRepository.findById(target.getId()).isPresent());
		assertTrue(userRepository.findById(target.getId()).orElseThrow().getAccountStatus()
				== AccountStatus.DISABLED);
		assertTrue(complaintRepository.findById(complaint.getId()).orElseThrow()
				.getAssignedSupervisor() == null);
		assertTrue(complaintHistoryRepository.findByComplaintIdOrderByCreatedAtAsc(complaint.getId())
				.stream().anyMatch(history -> history.getNote().contains("returned to the unassigned queue")));
	}

	@Test
	void superAdminCanSearchFilterPageAndViewStudentsThenSoftDeleteOne() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Department department = departmentRepository.save(new Department(
				"Student Management Department " + suffix, "SM" + suffix.toUpperCase(), false));
		Location campus = locationRepository.save(new Location(
				"Student Management Campus " + suffix, LocationType.CAMPUS, null));
		User student = new User("Student Management " + suffix,
				"student-management-" + suffix + "@campus.test",
				passwordEncoder.encode("StudentPassword@123"), Role.USER);
		student.setCollegeId("000" + suffix);
		student.setBranch("B.Tech - Computer Science");
		student.setYearOfStudy("2028");
		student.setStudentCategory(StudentCategory.DAY_SCHOLAR);
		student.setCampus(campus);
		student.setDepartment(department);
		student = userRepository.save(student);

		String token = login("superadmin@campus.test", "accessToken");
		mockMvc.perform(get("/api/v1/super-admin/students")
						.header("Authorization", "Bearer " + token)
						.param("page", "0")
						.param("size", "1")
						.param("search", suffix)
						.param("campusId", campus.getId().toString())
						.param("departmentId", department.getId().toString())
						.param("academicYear", "2028")
						.param("studentCategory", "DAY_SCHOLAR")
						.param("status", "ACTIVE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.totalElements").value(1))
				.andExpect(jsonPath("$.data.items[0].id").value(student.getId()))
				.andExpect(jsonPath("$.data.size").value(1));

		mockMvc.perform(get("/api/v1/super-admin/students/" + student.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.collegeId").value("000" + suffix))
				.andExpect(jsonPath("$.data.enrollmentNumber").value("000" + suffix))
				.andExpect(jsonPath("$.data.email").value(student.getEmail()));

		mockMvc.perform(delete("/api/v1/super-admin/students/" + student.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
		assertTrue(userRepository.findById(student.getId()).orElseThrow().getAccountStatus()
				== AccountStatus.DISABLED);
	}

	@Test
	void superAdminCanCreateAndEditStudentUsingDashboardFieldNamesWithoutPhone() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		Location campus = locationRepository.save(new Location(
				"Student Create Campus " + suffix, LocationType.CAMPUS, null));
		String token = login("superadmin@campus.test", "accessToken");

		String created = mockMvc.perform(post("/api/v1/super-admin/students")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("""
								{"name":"Student %s","enrollmentNumber":"000%s",
								"email":"student-create-%s@campus.test",
								"degreeAndBranch":"B.Tech - Computer Science","academicYear":"2028",
								"campusId":%d,"studentCategory":"DAY_SCHOLAR"}
								""".formatted(suffix, suffix, suffix, campus.getId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.enrollmentNumber").value("000" + suffix))
				.andExpect(jsonPath("$.data.degreeAndBranch").value("B.Tech - Computer Science"))
				.andExpect(jsonPath("$.data.academicYear").value("2028"))
				.andReturn().getResponse().getContentAsString();
		Long studentId = ((Number) JsonPath.read(created, "$.data.id")).longValue();

		mockMvc.perform(put("/api/v1/super-admin/students/" + studentId)
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"student-updated-" + suffix
								+ "@campus.test\",\"degreeAndBranch\":\"B.Sc - Mathematics\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.email").value("student-updated-" + suffix + "@campus.test"))
				.andExpect(jsonPath("$.data.degreeAndBranch").value("B.Sc - Mathematics"));
	}

	@Test
	void superAdminCannotDeleteOwnAccount() throws Exception {
		User superAdmin = userRepository.findByEmail("superadmin@campus.test").orElseThrow();
		String token = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(delete("/api/v1/super-admin/users/" + superAdmin.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error.code").value("CANNOT_DISABLE_SELF"));
		assertTrue(userRepository.findById(superAdmin.getId()).orElseThrow().getAccountStatus()
				== AccountStatus.ACTIVE);
	}

	@Test
	void superAdminManagementEndpointsSupportUserAssignmentsAndDefaultAdmin() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
		Department department = departmentRepository.save(new Department(
				"Management Department " + suffix, "M" + suffix, false));
		String token = login("superadmin@campus.test", "accessToken");
		String adminEmail = "managed-admin-" + suffix.toLowerCase() + "@campus.test";

		String createResponse = mockMvc.perform(post("/api/v1/super-admin/users")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"name\":\"Managed Admin\",\"email\":\"" + adminEmail
								+ "\",\"password\":\"ManagedAdmin@123\",\"role\":\"ADMIN\","
								+ "\"departmentIds\":[" + department.getId() + "],"
								+ "\"allDepartments\":false}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		Integer adminId = JsonPath.read(createResponse, "$.data.id");

		mockMvc.perform(get("/api/v1/super-admin/users")
						.header("Authorization", "Bearer " + token)
						.param("search", "Managed Admin")
						.param("role", "ADMIN")
						.param("status", "ACTIVE")
						.param("departmentId", department.getId().toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].id").value(hasItem(adminId)));
		mockMvc.perform(get("/api/v1/super-admin/admins")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		mockMvc.perform(put("/api/v1/super-admin/users/" + adminId)
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"name\":\"Updated Managed Admin\",\"departmentIds\":["
								+ department.getId() + "],\"allDepartments\":false}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value("Updated Managed Admin"));
		mockMvc.perform(get("/api/v1/super-admin/admins/" + adminId + "/departments")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.departmentIds").value(hasItem(department.getId().intValue())));
		mockMvc.perform(put("/api/v1/super-admin/admins/" + adminId + "/departments")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"departmentIds\":[" + department.getId()
								+ "],\"allDepartments\":false}"))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/super-admin/departments/" + department.getId() + "/default-admin")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"adminId\":" + adminId + "}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.defaultResponsibleAdminId").value(adminId));
		mockMvc.perform(get("/api/v1/super-admin/departments/" + department.getId() + "/default-admin")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.defaultResponsibleAdminName").value("Updated Managed Admin"));

		mockMvc.perform(put("/api/v1/super-admin/users/" + adminId + "/role")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"role\":\"ADMIN\",\"departmentIds\":[" + department.getId()
								+ "],\"allDepartments\":false}"))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/v1/super-admin/users/" + adminId + "/status")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"accountStatus\":\"SUSPENDED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.accountStatus").value("SUSPENDED"));
		mockMvc.perform(patch("/api/v1/super-admin/users/" + adminId + "/status")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"accountStatus\":\"ACTIVE\"}"))
				.andExpect(status().isOk());

		String supervisorEmail = "managed-supervisor-" + suffix.toLowerCase() + "@campus.test";
		mockMvc.perform(post("/api/v1/super-admin/users")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content("{\"name\":\"Managed Supervisor\",\"email\":\"" + supervisorEmail
								+ "\",\"password\":\"ManagedSupervisor@123\",\"role\":\"SUPERVISOR\","
								+ "\"departmentIds\":[" + department.getId() + "]}"))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/super-admin/supervisors")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
	}

	@Test
	void hodRouteRejectsSubmissionWhenUserDepartmentHasNoActiveHod() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
		Department studentDepartment = departmentRepository.save(new Department(
				"No HOD Route Department " + suffix, "NH" + suffix, false));
		Department categoryDepartment = departmentRepository.save(new Department(
				"HOD Route Category Department " + suffix, "HC" + suffix, false));
		Category category = categoryRepository.save(new Category(
				"HOD route category " + suffix, categoryDepartment, Priority.MEDIUM, false, false));
		User student = new User("No HOD Student " + suffix,
				"no-hod-student-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("NoHodStudent@123"), Role.USER);
		student.setDepartment(studentDepartment);
		student.setEmailVerified(true);
		userRepository.save(student);
		String studentToken = login(student.getEmail(), "NoHodStudent@123", "accessToken");

		mockMvc.perform(post("/api/v1/complaints")
						.header("Authorization", "Bearer " + studentToken)
						.contentType(APPLICATION_JSON)
						.content("{\"title\":\"HOD complaint\",\"description\":\"Please review\","
								+ "\"categoryId\":" + category.getId()
								+ ",\"locationId\":null,\"busNumber\":null,\"route\":null,"
								+ "\"stop\":null,\"priority\":\"MEDIUM\",\"shared\":false,"
								+ "\"routingType\":\"DEPARTMENT_HOD\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("DEPARTMENT_HOD_UNAVAILABLE"));
	}

	@Test
	void departmentAdminComplaintListIncludesOwnHodAndGeneralComplaints() throws Exception {
		Complaint inDepartment = assignedTestComplaint("hod-scope");
		Complaint otherDepartment = assignedTestComplaint("other-scope");
		inDepartment.setRoutingType(com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD);
		otherDepartment.setRoutingType(com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD);
		complaintRepository.save(inDepartment);
		complaintRepository.save(otherDepartment);
		String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
		User departmentAdmin = new User("Scoped HOD " + suffix,
				"scoped-hod-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("DepartmentHod@123"), Role.ADMIN);
		departmentAdmin.setDepartment(inDepartment.getDepartment());
		userRepository.save(departmentAdmin);
		String adminToken = login(departmentAdmin.getEmail(), "DepartmentHod@123", "accessToken");

		mockMvc.perform(get("/api/v1/admin/complaints")
						.header("Authorization", "Bearer " + adminToken)
						.param("departmentId", otherDepartment.getDepartment().getId().toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(inDepartment.getTrackingId())))
				.andExpect(jsonPath("$.data.items[*].trackingId").value(not(hasItem(otherDepartment.getTrackingId()))));
	}

	@Test
	void adminComplaintScopeSupportsMultipleAndAllDepartmentAssignments() throws Exception {
		Complaint first = assignedTestComplaint("multi-admin-a");
		Complaint second = assignedTestComplaint("multi-admin-b");
		Complaint third = assignedTestComplaint("multi-admin-c");
		for (Complaint complaint : java.util.List.of(first, second, third)) {
			complaint.setRoutingType(com.campusResolve.enums.ComplaintRoutingType.DEPARTMENT_HOD);
			complaintRepository.save(complaint);
		}

		String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
		User selectedAdmin = new User("Selected Admin " + suffix,
				"selected-admin-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("DepartmentHod@123"), Role.ADMIN);
		selectedAdmin.setAssignedDepartments(new java.util.HashSet<>(
				java.util.List.of(first.getDepartment(), second.getDepartment())));
		selectedAdmin = userRepository.save(selectedAdmin);
		String selectedToken = login(selectedAdmin.getEmail(), "DepartmentHod@123", "accessToken");

		mockMvc.perform(get("/api/v1/admin/complaints")
						.header("Authorization", "Bearer " + selectedToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(first.getTrackingId())))
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(second.getTrackingId())))
				.andExpect(jsonPath("$.data.items[*].trackingId").value(not(hasItem(third.getTrackingId()))));

		User allDepartmentsAdmin = new User("All Departments Admin " + suffix,
				"all-departments-" + suffix.toLowerCase() + "@campus.test",
				passwordEncoder.encode("DepartmentHod@123"), Role.ADMIN);
		allDepartmentsAdmin.setAllDepartments(true);
		allDepartmentsAdmin = userRepository.save(allDepartmentsAdmin);
		String allDepartmentsToken = login(
				allDepartmentsAdmin.getEmail(), "DepartmentHod@123", "accessToken");

		mockMvc.perform(get("/api/v1/admin/complaints")
						.header("Authorization", "Bearer " + allDepartmentsToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(first.getTrackingId())))
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(second.getTrackingId())))
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(third.getTrackingId())));
	}

	@Test
	void complainantTimelineShowsForwardedAssigneeByName() throws Exception {
		Complaint complaint = assignedTestComplaint("forward-name");
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		User target = new User("Forward Target " + suffix, "forward-target-" + suffix + "@campus.test",
				passwordEncoder.encode("ForwardPassword@123"), Role.SUPERVISOR);
		target.setDepartment(complaint.getDepartment());
		target = userRepository.save(target);

		String superAdminToken = login("superadmin@campus.test", "accessToken");
		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/forward")
						.header("Authorization", "Bearer " + superAdminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"assigneeId\":" + target.getId() + ",\"note\":\"Forwarded for review\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.assigneeId").value(target.getId()))
				.andExpect(jsonPath("$.data.assigneeName").value(target.getName()));

		String studentToken = login("student@campus.test", "accessToken");
		String timeline = mockMvc.perform(get("/api/v1/complaints/" + complaint.getTrackingId() + "/timeline")
						.header("Authorization", "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].note")
						.value("Complaint forwarded to " + target.getName()
								+ " (SUPERVISOR): Forwarded for review"))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertTrue(timeline.contains(target.getName()));
	}

	@Test
	void supervisorCanChooseEligibleSupervisorOrDepartmentAdminToForward() throws Exception {
		Complaint complaint = assignedTestComplaint("forward-options");
		String suffix = UUID.randomUUID().toString().substring(0, 8);

		User targetSupervisor = new User("Target Supervisor " + suffix,
				"target-supervisor-" + suffix + "@campus.test",
				passwordEncoder.encode("ForwardPassword@123"), Role.SUPERVISOR);
		targetSupervisor.setDepartment(complaint.getDepartment());
		targetSupervisor = userRepository.save(targetSupervisor);

		User departmentAdmin = new User("Department Admin " + suffix,
				"department-admin-" + suffix + "@campus.test",
				passwordEncoder.encode("ForwardPassword@123"), Role.ADMIN);
		departmentAdmin.setDepartment(complaint.getDepartment());
		departmentAdmin = userRepository.save(departmentAdmin);

		User superAdmin = userRepository.findByEmail("superadmin@campus.test").orElseThrow();
		String supervisorToken = login("supervisor@campus.test", "accessToken");
		String targets = mockMvc.perform(get("/api/v1/supervisor/complaints/"
						+ complaint.getId() + "/forward-targets")
						.header("Authorization", "Bearer " + supervisorToken))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertTrue(targets.contains(targetSupervisor.getName()));
		assertTrue(targets.contains(departmentAdmin.getName()));
		assertFalse(targets.contains(superAdmin.getName()));

		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/forward")
						.header("Authorization", "Bearer " + supervisorToken)
						.contentType(APPLICATION_JSON)
						.content("{\"assigneeId\":" + superAdmin.getId() + "}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/forward")
						.header("Authorization", "Bearer " + supervisorToken)
						.contentType(APPLICATION_JSON)
						.content("{\"assigneeId\":" + departmentAdmin.getId() + "}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.assigneeId").value(departmentAdmin.getId()))
				.andExpect(jsonPath("$.data.assigneeName").value(departmentAdmin.getName()));
	}

	@Test
	void adminCanViewComplaintsAtRiskWithinTheNextDay() throws Exception {
		Complaint complaint = assignedTestComplaint("risk");
		String superAdminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(get("/api/v1/admin/complaints/at-risk")
						.header("Authorization", "Bearer " + superAdminToken)
						.param("withinHours", "24"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items[*].trackingId")
						.value(hasItem(complaint.getTrackingId())));
	}

	@Test
	void superAdminCanImportStudentsAndStudentsCanChangePassword() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String email = "bulk-" + suffix + "@example.test";
		Department studentDepartment = departmentRepository.save(new Department(
				"Imported Student Department " + suffix,
				"IS" + suffix.substring(0, 6).toUpperCase(), false));
		String superAdminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(post("/api/v1/super-admin/users/import")
						.header("Authorization", "Bearer " + superAdminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"emails\":[\"" + email + "\"],"
								+ "\"departmentId\":" + studentDepartment.getId() + "}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.importedCount").value(1))
				.andExpect(jsonPath("$.data.alreadyRegisteredCount").value(0));

		User importedUser = userRepository.findByEmail(email).orElseThrow();
		org.junit.jupiter.api.Assertions.assertEquals(Role.USER, importedUser.getRole());
		org.junit.jupiter.api.Assertions.assertEquals(studentDepartment.getId(),
				importedUser.getDepartment().getId());
		org.junit.jupiter.api.Assertions.assertTrue(importedUser.isEmailVerified());

		String studentToken = login(email, "TestStudentPassword@123", "accessToken");
		mockMvc.perform(post("/api/v1/auth/change-password")
						.header("Authorization", "Bearer " + studentToken)
						.contentType(APPLICATION_JSON)
						.content("{\"currentPassword\":\"TestStudentPassword@123\","
								+ "\"newPassword\":\"NewStudentPassword@123\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value("Password changed successfully"));
		login(email, "NewStudentPassword@123", "accessToken");
		mockMvc.perform(post("/api/v1/super-admin/users/import")
						.header("Authorization", "Bearer " + superAdminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"emails\":[\"" + email + "\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.importedCount").value(0))
				.andExpect(jsonPath("$.data.alreadyRegisteredCount").value(1));
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\","
								+ "\"password\":\"TestStudentPassword@123\"}"))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/super-admin/users/import")
						.header("Authorization", "Bearer " + login("student@campus.test", "accessToken"))
						.contentType(APPLICATION_JSON)
						.content("{\"emails\":[\"another-" + suffix + "@example.test\"]}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void importingPreviouslyUnverifiedStudentSetsConfiguredSharedPassword() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String email = "pending-" + suffix + "@example.test";
		userRepository.save(new User("Pending Student", email, "old-random-hash", Role.USER));
		String superAdminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(post("/api/v1/super-admin/users/import")
						.header("Authorization", "Bearer " + superAdminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"emails\":[\"" + email + "\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.importedCount").value(1))
				.andExpect(jsonPath("$.data.alreadyRegisteredCount").value(0));

		login(email, "TestStudentPassword@123", "accessToken");
	}

	@Test
	void supervisorApiRejectsUserRole() throws Exception {
		String userToken = login("student@campus.test", "accessToken");
		mockMvc.perform(get("/api/v1/supervisor/workload")
						.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void usersCanFindAndUpvoteSharedSameCampusComplaintsOnlyOnce() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Location campus = locationRepository.save(new Location(
				"Test Campus " + suffix, LocationType.CAMPUS, null));
		Department department = departmentRepository.save(new Department(
				"Test Department " + suffix, "T" + suffix, false));
		Category category = categoryRepository.save(new Category(
				"Test Category " + suffix, department, Priority.MEDIUM, false, false));

		User owner = new User("Complaint Owner", "owner-" + suffix + "@example.test", "hash", Role.USER);
		owner.setCampus(campus);
		userRepository.save(owner);
		User voter = new User("Complaint Voter", "voter-" + suffix + "@example.test", "hash", Role.USER);
		voter.setCampus(campus);
		userRepository.save(voter);

		Instant now = Instant.now();
		Complaint complaint = new Complaint(
				"Water pipe leakage " + suffix,
				"Water pipe leakage near building " + suffix,
				category, department, campus, Priority.MEDIUM, owner,
				now.plusSeconds(3600), now.plusSeconds(86400));
		complaint.setShared(true);
		complaint.setTrackingId("CMP-TEST-" + suffix);
		complaintRepository.save(complaint);

		String token = jwtService.generateToken(voter);
		String duplicateRequest = """
				{"title":"Water pipe problem %s","description":"Leakage near building %s","categoryId":%d,"locationId":%d}
				""".formatted(suffix, suffix, category.getId(), campus.getId());

		String duplicateResponse = mockMvc.perform(post("/api/v1/complaints/check-duplicates")
						.header("Authorization", "Bearer " + token)
						.contentType(APPLICATION_JSON)
						.content(duplicateRequest))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].trackingId").value(complaint.getTrackingId()))
				.andExpect(jsonPath("$.data[0].upvoteCount").value(0))
				.andReturn()
				.getResponse()
				.getContentAsString();
		String matchedTrackingId = JsonPath.read(duplicateResponse, "$.data[0].trackingId");

		mockMvc.perform(put("/api/v1/complaints/" + matchedTrackingId + "/upvote")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.upvoteCount").value(1))
				.andExpect(jsonPath("$.data.upvoted").value(true));

		mockMvc.perform(put("/api/v1/complaints/" + matchedTrackingId + "/upvote")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.upvoteCount").value(1));

		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
						.delete("/api/v1/complaints/" + matchedTrackingId + "/upvote")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.upvoteCount").value(0))
				.andExpect(jsonPath("$.data.upvoted").value(false));
	}

	@Test
	void campusPulseShowsOnlyAggregatedSharedUnrestrictedReports() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Location campus = locationRepository.save(new Location(
				"Pulse Campus " + suffix, LocationType.CAMPUS, null));
		Location building = locationRepository.save(new Location(
				"Pulse Building " + suffix, LocationType.BUILDING, campus));
		Location floor = locationRepository.save(new Location(
				"Pulse Floor 1 " + suffix, LocationType.FLOOR, building));
		Department department = departmentRepository.save(new Department(
				"Pulse Department " + suffix, "P" + suffix, false));
		Category category = categoryRepository.save(new Category(
				"Pulse Category " + suffix, department, Priority.MEDIUM, false, false));
		User owner = new User("Pulse Owner", "pulse-" + suffix + "@example.test", "hash", Role.USER);
		owner.setCampus(campus);
		userRepository.save(owner);

		for (int i = 0; i < 3; i++) {
			Instant now = Instant.now();
			Complaint complaint = new Complaint("Shared pulse " + i, "Shared report",
					category, department, floor, Priority.MEDIUM, owner,
					now.plusSeconds(3600), now.plusSeconds(86400));
			complaint.setShared(true);
			complaint.setTrackingId("CMP-PULSE-" + suffix + "-" + i);
			complaintRepository.save(complaint);
		}

		mockMvc.perform(get("/api/v1/campuses/" + campus.getId() + "/pulse")
						.header("Authorization", "Bearer " + jwtService.generateToken(owner)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.visibleReportCount").value(3))
				.andExpect(jsonPath("$.data.hotspots[0].locationName").value(floor.getName()))
				.andExpect(jsonPath("$.data.hotspots[0].reportCount").value(3))
				.andExpect(jsonPath("$.data.hotspots[0].reporterName").doesNotExist());
	}

	@Test
	void suspectedMisuseRequiresAdminReviewAndReturnsToWorkWithTimeline() throws Exception {
		Complaint complaint = assignedTestComplaint("review");
		String supervisorToken = login("supervisor@campus.test", "accessToken");
		String ownerToken = login("student@campus.test", "accessToken");
		String adminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/reject")
						.header("Authorization", "Bearer " + supervisorToken)
						.contentType(APPLICATION_JSON)
						.content("{\"reason\":\"  \",\"suspectedMisuse\":false}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/reject")
						.header("Authorization", "Bearer " + supervisorToken)
						.contentType(APPLICATION_JSON)
						.content("{\"reason\":\"Possible deliberate misuse\",\"suspectedMisuse\":true}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("ADMIN_REVIEW"));

		mockMvc.perform(get("/api/v1/complaints/" + complaint.getTrackingId() + "/timeline")
						.header("Authorization", "Bearer " + ownerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].toStatus").value("ADMIN_REVIEW"))
				.andExpect(jsonPath("$.data[0].changedBy").value("Test Supervisor"))
				.andExpect(jsonPath("$.data[0].note").value(
						org.hamcrest.Matchers.containsString("Possible deliberate misuse")));

		mockMvc.perform(get("/api/v1/admin/complaints/reviews")
						.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.items[*].trackingId").value(hasItem(complaint.getTrackingId())));

		mockMvc.perform(post("/api/v1/admin/complaints/" + complaint.getTrackingId() + "/review")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"decision\":\"REOPEN_FOR_WORK\",\"reason\":\"Review found it needs investigation\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("REOPENED"));
	}

	@Test
	void rejectedComplaintCanBeAppealedAndAdminCanUpholdRejection() throws Exception {
		Complaint complaint = assignedTestComplaint("appeal");
		String supervisorToken = login("supervisor@campus.test", "accessToken");
		String ownerToken = login("student@campus.test", "accessToken");
		String adminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/reject")
						.header("Authorization", "Bearer " + supervisorToken)
						.contentType(APPLICATION_JSON)
						.content("{\"reason\":\"Verified duplicate\",\"suspectedMisuse\":false}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("REJECTED"));

		mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/appeal")
						.header("Authorization", "Bearer " + ownerToken)
						.contentType(APPLICATION_JSON)
						.content("{\"reason\":\"This is not a duplicate; the location differs\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("APPEAL_PENDING"));

		mockMvc.perform(post("/api/v1/admin/complaints/" + complaint.getTrackingId() + "/review")
						.header("Authorization", "Bearer " + adminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"decision\":\"UPHOLD_REJECTION\",\"reason\":\"Duplicate confirmed\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("REJECTED"));
	}

	@Test
	void fiveAdminConfirmedMisuseCasesLowerNextNonCriticalComplaintPriority() throws Exception {
		String supervisorToken = login("supervisor@campus.test", "accessToken");
		String studentToken = login("student@campus.test", "accessToken");
		String adminToken = login("superadmin@campus.test", "accessToken");

		for (int i = 0; i < 5; i++) {
			Complaint complaint = assignedTestComplaint("misuse");
			mockMvc.perform(post("/api/v1/complaints/" + complaint.getTrackingId() + "/reject")
							.header("Authorization", "Bearer " + supervisorToken)
							.contentType(APPLICATION_JSON)
							.content("{\"reason\":\"Possible deliberate misuse\",\"suspectedMisuse\":true}"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.status").value("ADMIN_REVIEW"));

			mockMvc.perform(post("/api/v1/admin/complaints/" + complaint.getTrackingId() + "/review")
							.header("Authorization", "Bearer " + adminToken)
							.contentType(APPLICATION_JSON)
							.content("{\"decision\":\"CONFIRM_MISUSE\",\"reason\":\"Intentional misuse confirmed\"}"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.status").value("REJECTED"));
		}

		Category category = categoryRepository.findAll().stream()
				.filter(item -> item.getName().startsWith("Review Category "))
				.findFirst()
				.orElseThrow();
		String request = """
				{"title":"Another report","description":"A new non-critical complaint","categoryId":%d,
				"locationId":null,"busNumber":null,"route":null,"stop":null,"priority":"MEDIUM","shared":false}
				""".formatted(category.getId());

		mockMvc.perform(post("/api/v1/complaints")
						.header("Authorization", "Bearer " + studentToken)
						.contentType(APPLICATION_JSON)
						.content(request))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.priority").value("LOW"));
	}

	private Complaint assignedTestComplaint(String prefix) {
		String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Department department = departmentRepository.save(new Department(
				"Review Department " + suffix, "R" + suffix, false));
		Category category = categoryRepository.save(new Category(
				"Review Category " + suffix, department, Priority.MEDIUM, false, false));
		User owner = userRepository.findByEmail("student@campus.test").orElseThrow();
		User supervisor = userRepository.findByEmail("supervisor@campus.test").orElseThrow();
		Instant now = Instant.now();
		Complaint complaint = new Complaint("Review complaint " + suffix, "Test complaint",
				category, department, null, Priority.MEDIUM, owner,
				now.plusSeconds(3600), now.plusSeconds(86400));
		complaint.setTrackingId("CMP-" + prefix.toUpperCase() + "-" + suffix);
		complaint.setAssignedSupervisor(supervisor);
		complaint.setStatus(ComplaintStatus.ASSIGNED);
		return complaintRepository.save(complaint);
	}

	private String login(String email, String tokenField) throws Exception {
		return login(email, "Password@123", tokenField);
	}

	private String login(String email, String password, String tokenField) throws Exception {
		String response = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(response, "$.data." + tokenField);
	}
}
