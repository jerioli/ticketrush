package com.ticketrush.events.application;

import com.ticketrush.common.exception.ForbiddenOperationException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventRepository;
import com.ticketrush.rbac.RoleName;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class EventAccessService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public EventAccessService(EventRepository eventRepository, UserRepository userRepository) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    public Event load(UUID eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
    }

    public Event loadOwned(UUID eventId, UUID userId) {
        Event event = load(eventId);
        User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        boolean isOwner = event.getOrganizer().getId().equals(userId);
        boolean isAdmin = currentUser.getRoles().stream()
                .anyMatch(role -> RoleName.ADMIN.name().equals(role.getName()));
        if (!isOwner && !isAdmin) {
            throw new ForbiddenOperationException("You do not manage this event");
        }
        return event;
    }
}
