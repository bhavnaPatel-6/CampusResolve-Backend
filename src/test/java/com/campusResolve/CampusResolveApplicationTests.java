package com.campusResolve;

import com.jayway.jsonpath.JsonPath;
import com.campusResolve.entity.Category;
import com.campusResolve.entity.Complaint;
import com.campusResolve.entity.Department;
import com.campusResolve.entity.Location;
import com.campusResolve.entity.User;
import com.campusResolve.enums.LocationType;
import com.campusResolve.enums.Priority;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.ComplaintRepository;
import com.campusResolve.repository.DepartmentRepository;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.UserRepository;
import com.campusResolve.security.JWTService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:campusresolve;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop",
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
	private JWTService jwtService;

	@Test
	void contextLoads() {
	}

	@Test
	void publicHealthAndRoadmapCatalogRoutesAreAvailable() throws Exception {
		mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/departments/1/categories")).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/locations/campuses")).andExpect(status().isOk());
	}

	@Test
	void adminApiRequiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/admin/dashboard")).andExpect(status().isUnauthorized());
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
	void superAdminCanImportStudentEmailsAndPasswordSetupRequestIsPublic() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		String email = "bulk-" + suffix + "@example.test";
		String superAdminToken = login("superadmin@campus.test", "accessToken");

		mockMvc.perform(post("/api/v1/super-admin/users/import")
						.header("Authorization", "Bearer " + superAdminToken)
						.contentType(APPLICATION_JSON)
						.content("{\"emails\":[\"" + email + "\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.importedCount").value(1))
				.andExpect(jsonPath("$.data.alreadyRegisteredCount").value(0));

		User importedUser = userRepository.findByEmail(email).orElseThrow();
		org.junit.jupiter.api.Assertions.assertEquals(Role.USER, importedUser.getRole());
		assertFalse(importedUser.isEmailVerified());

		mockMvc.perform(post("/api/v1/auth/password-setup/request-otp")
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"missing-" + suffix + "@example.test\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value(
						"If this email is eligible, a password setup code will be sent."));

		mockMvc.perform(post("/api/v1/super-admin/users/import")
						.header("Authorization", "Bearer " + login("student@campus.test", "accessToken"))
						.contentType(APPLICATION_JSON)
						.content("{\"emails\":[\"another-" + suffix + "@example.test\"]}"))
				.andExpect(status().isForbidden());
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

	private String login(String email, String tokenField) throws Exception {
		String response = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"Password@123\"}"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(response, "$.data." + tokenField);
	}
}
