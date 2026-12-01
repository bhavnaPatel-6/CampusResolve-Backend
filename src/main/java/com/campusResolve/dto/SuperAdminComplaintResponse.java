package com.campusResolve.dto;

import com.campusResolve.entity.Complaint;

public record SuperAdminComplaintResponse(ComplaintResponse complaint, Complainant complainant) {
    public static SuperAdminComplaintResponse from(Complaint complaint) {
        return new SuperAdminComplaintResponse(
                ComplaintResponse.from(complaint),
                new Complainant(
                        complaint.getSubmittedBy().getId(),
                        complaint.getSubmittedBy().getName(),
                        complaint.getSubmittedBy().getEmail()));
    }

    public record Complainant(Long id, String name, String email) {
    }
}
