package com.example.hellospring.content;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ContentServiceTest {
    private final ContentRepository repository = mock(ContentRepository.class);
    private final ContentCache cache = mock(ContentCache.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final ContentService service = new ContentService(repository, cache, transactions);

    @Test
    void cacheHitNeverQueriesTheDatabase() {
        ContentResponse response = ContentResponse.from(article("Cached"));
        when(cache.get(7)).thenReturn(response);
        assertSame(response, service.findById(7));
        verifyNoInteractions(repository, transactions);
    }

    @Test
    void fillsCacheOnMissForAnExistingRecord() {
        when(repository.findById(7L)).thenReturn(Optional.of(article("Original")));
        ContentResponse response = service.findById(7);
        assertEquals("Original", response.title());
        var order = inOrder(cache, repository);
        order.verify(cache).get(7);
        order.verify(repository).findById(7L);
        order.verify(cache).save(response);
    }

    @Test
    void invalidatesOnlyAfterSuccessfulCommit() {
        TransactionStatus transaction = mock(TransactionStatus.class);
        when(transactions.getTransaction(any())).thenReturn(transaction);
        when(repository.findById(7L)).thenReturn(Optional.of(article("Original")));
        assertEquals("Revised", service.update(7, request()).title());
        var order = inOrder(transactions, cache);
        order.verify(transactions).commit(transaction);
        order.verify(cache).remove(7);
    }

    @Test
    void preservesCacheWhenCommitFails() {
        TransactionStatus transaction = mock(TransactionStatus.class);
        when(transactions.getTransaction(any())).thenReturn(transaction);
        when(repository.findById(7L)).thenReturn(Optional.of(article("Original")));
        doThrow(new OptimisticLockingFailureException("concurrent update")).when(transactions).commit(transaction);
        assertThrows(OptimisticLockingFailureException.class, () -> service.update(7, request()));
        verifyNoInteractions(cache);
    }

    private Content article(String title) {
        Content article = new Content();
        article.setType(ContentType.ARTICLE);
        article.setTitle(title);
        return article;
    }

    private ContentRequest request() {
        return new ContentRequest(ContentType.ARTICLE, " Revised ", null, null, null, null, null, null);
    }
}
