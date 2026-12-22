package com.support.ticketassistant.controller;

import com.support.ticketassistant.domain.Ticket;
import com.support.ticketassistant.domain.TicketStatus;
import com.support.ticketassistant.dto.CreateTicketRequest;
import com.support.ticketassistant.dto.TicketResponse;
import com.support.ticketassistant.eval.RagasEvaluator;
import com.support.ticketassistant.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final RagasEvaluator ragasEvaluator;

    public TicketController(TicketService ticketService, RagasEvaluator ragasEvaluator) {
        this.ticketService = ticketService;
        this.ragasEvaluator = ragasEvaluator;
    }

    @PostMapping
    public ResponseEntity<TicketResponse> createTicket(@Valid @RequestBody CreateTicketRequest request) {
        Ticket ticket = ticketService.createTicket(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(TicketResponse.from(ticket));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketResponse> getTicket(@PathVariable Integer id) {
        Ticket ticket = ticketService.getTicket(id);
        return ResponseEntity.ok(TicketResponse.from(ticket));
    }

    /** RAGAS-style scores for a completed ticket: faithfulness and answer relevancy (both 0-1). */
    @GetMapping("/{id}/evaluation")
    public ResponseEntity<?> evaluateTicket(@PathVariable Integer id) {
        Ticket ticket = ticketService.getTicket(id);
        if (!ragasEvaluator.isAvailable()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Evaluation needs a real LLM; it is not available with llm.provider=mock"));
        }
        if (ticket.getStatus() != TicketStatus.COMPLETED || ticket.getAnalysis() == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Ticket analysis is not completed yet (status " + ticket.getStatus() + ")"));
        }
        return ResponseEntity.ok(ragasEvaluator.evaluate(ticket));
    }
}