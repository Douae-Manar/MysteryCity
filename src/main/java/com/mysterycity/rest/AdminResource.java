package com.mysterycity.rest;

import com.mysterycity.entity.Feedback;
import com.mysterycity.service.FeedbackService;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Path("/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminResource {

    @Inject
    private FeedbackService feedbackService;

    @GET
    @Path("/stats")
    public Response getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", 0);
        stats.put("activeUsers", 0);
        stats.put("totalFeedbacks", feedbackService.countAll());
        stats.put("averageRating", feedbackService.getAverageRating());
        return Response.ok(stats).build();
    }

    @GET
    @Path("/feedbacks")
    public Response getAllFeedbacks() {
        List<Feedback> feedbacks = feedbackService.findAll();
        return Response.ok(feedbacks).build();
    }

    @GET
    @Path("/feedbacks/{id}")
    public Response getFeedback(@PathParam("id") Long id) {
        Feedback feedback = feedbackService.findById(id);
        if (feedback == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(feedback).build();
    }

    @DELETE
    @Path("/feedbacks/{id}")
    public Response deleteFeedback(@PathParam("id") Long id) {
        feedbackService.delete(id);
        return Response.ok().build();
    }
}
