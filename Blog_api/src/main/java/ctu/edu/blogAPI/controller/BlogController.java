package ctu.edu.blogAPI.controller;

import ctu.edu.blogAPI.dto.BlogDTO;
import ctu.edu.blogAPI.dto.CommentDTO;
import ctu.edu.blogAPI.dto.request.BlogAccessRequest;
import ctu.edu.blogAPI.dto.request.BlogCommentRequest;
import ctu.edu.blogAPI.dto.request.BlogCreateRequest;
import ctu.edu.blogAPI.dto.request.BlogLikeRequest;
import ctu.edu.blogAPI.dto.request.CommentLikeRequest;
import ctu.edu.blogAPI.dto.request.CommentReplyRequest;
import ctu.edu.blogAPI.dto.request.BlogShareRequest;
import ctu.edu.blogAPI.dto.request.BlogUpdateRequest;
import ctu.edu.blogAPI.dto.response.BlogAccessResponse;
import ctu.edu.blogAPI.dto.response.BlogCommentResponse;
import ctu.edu.blogAPI.dto.response.BlogCreateResponse;
import ctu.edu.blogAPI.dto.response.BlogLikeResponse;
import ctu.edu.blogAPI.dto.response.CommentLikeResponse;
import ctu.edu.blogAPI.dto.response.CommentReplyResponse;
import ctu.edu.blogAPI.dto.response.BlogShareResponse;
import ctu.edu.blogAPI.dto.response.BlogUpdateResponse;
import ctu.edu.blogAPI.service.BlogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

import static ctu.edu.blogAPI.constants.BlogsConstants.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class BlogController {

    private final BlogService blogService;

    @GetMapping("/soulspaces")
    public List<BlogDTO> getAllBlogs() {
        return blogService.getAllPublishedBlogs();
    }

    @GetMapping("/blogs/{userId}/all")
    public List<BlogDTO> getAllBlogsByUser(@PathVariable String userId) {
        return blogService.getAllBlogsByUser(userId);
    }

    @GetMapping("/blogs/{userId}/blogs")
    public List<BlogDTO> getAllPublicBlogsByUser(@PathVariable String userId) {
        return blogService.getAllPublicBlogByUserId(userId);
    }

    @GetMapping("/blogs/{blogId}")
    public ResponseEntity<BlogDTO> getBlogDetails(@PathVariable String blogId) {
        BlogDTO response = blogService.getBlogDetails(blogId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/blogs/{blogId}/comments")
    public ResponseEntity<List<CommentDTO>> getComments(@PathVariable String blogId) {
        return ResponseEntity.ok(blogService.getCommentsByBlog(blogId));
    }

    @PostMapping("/blogs/{blogId}/comments")
    public ResponseEntity<BlogCommentResponse> addComment(
            @PathVariable String blogId,
            @RequestBody BlogCommentRequest request) {
        return ResponseEntity.ok(blogService.addComment(blogId, request));
    }


    @PostMapping("/blogs/{blogId}/comments/{commentId}/reply")
    public ResponseEntity<CommentReplyResponse> addReply(
            @PathVariable String blogId,
            @PathVariable String commentId,
            @RequestBody CommentReplyRequest request) {
        return ResponseEntity.ok(blogService.addReply(blogId, commentId, request));
    }

    @PostMapping("/blogs/{blogId}/comments/{commentId}/like")
    public ResponseEntity<CommentLikeResponse> toggleCommentLike(
            @PathVariable String blogId,
            @PathVariable String commentId,
            @RequestBody CommentLikeRequest request) {
        return ResponseEntity.ok(blogService.toggleCommentLike(blogId, commentId, request));
    }

    @PostMapping("/blogs/{blogId}/like")
    public ResponseEntity<BlogLikeResponse> toggleLike(
            @PathVariable String blogId,
            @RequestBody BlogLikeRequest request) {
        return ResponseEntity.ok(blogService.toggleLike(blogId, request));
    }

    @PostMapping(value = "/blogs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BlogCreateResponse> createBlog(
            @ModelAttribute BlogCreateRequest request) {
        BlogCreateResponse response = blogService.initBlog(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("blogs/access")
    public ResponseEntity<BlogAccessResponse> updateBlogAccess(@RequestBody BlogAccessRequest request) {
        BlogAccessResponse response = blogService.updateAccess(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/blogs/{blogId}/share")
    public ResponseEntity<BlogShareResponse> shareBlog(
            @PathVariable String blogId,
            @RequestBody BlogShareRequest request
    ) {
        BlogShareResponse response = blogService.shareBlog(blogId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/blogs/{blogId}")
    public ResponseEntity<String> deleteBlog(@PathVariable String blogId) {
        blogService.deleteBlog(blogId);
        return ResponseEntity.ok(SUCCESS_DELETE_BLOG);
    }

    @PatchMapping(value = "blogs-details", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<?> updatePost(@ModelAttribute BlogUpdateRequest request) throws IOException {
        BlogUpdateResponse updated = blogService.updateBlog(request);
        return ResponseEntity.ok(updated);
    }
}
