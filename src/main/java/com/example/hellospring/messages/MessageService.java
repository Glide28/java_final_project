package com.example.hellospring.messages;

import com.example.hellospring.web.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MessageService {
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public MessageService(MessageRepository messageRepository, UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> getLatestMessagesNPlus1() {
        return messageRepository.findTop30ByOrderByCreatedAtDesc().stream()
                .map(MessageResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> getLatestMessagesOptimized() {
        return messageRepository.findTop30ByContentIsNotNullOrderByCreatedAtDesc().stream()
                .map(MessageResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MessageResponse getMessage(long id) {
        Message message = messageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Message " + id + " not found"));
        return MessageResponse.from(message);
    }

    @Transactional(readOnly = true)
    public Message getMessageToFail(long id) {
        return messageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Message " + id + " not found"));
    }

    @Transactional
    public MessageResponse create(CreateMessageRequest request) {
        validateRequest(request);
        String username = request.username().trim();
        User author = userRepository.findByUsername(username)
                .orElseGet(() -> userRepository.save(new User(username)));
        Message saved = messageRepository.save(new Message(request.content().trim(), author));
        return MessageResponse.from(saved);
    }

    private void validateRequest(CreateMessageRequest request) {
        if (request == null || request.content() == null || request.content().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content must not be empty");
        }
        if (request.username() == null || request.username().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username must not be empty");
        }
    }
}
