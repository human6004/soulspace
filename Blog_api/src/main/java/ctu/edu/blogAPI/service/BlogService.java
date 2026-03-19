package ctu.edu.blogAPI.service;

import ctu.edu.blogAPI.dto.BlogDTO;
import ctu.edu.blogAPI.dto.CommentDTO;
import ctu.edu.blogAPI.dto.FileResult;
import ctu.edu.blogAPI.dto.SharedBlogDTO;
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
import ctu.edu.blogAPI.dto.response.UserResponse;
import ctu.edu.blogAPI.entities.Blog;
import ctu.edu.blogAPI.entities.Comment;
import ctu.edu.blogAPI.entities.SharedBlog;
import ctu.edu.blogAPI.entities.User;
import ctu.edu.blogAPI.entities.UserInfo;
import ctu.edu.blogAPI.exception.BlogNotFoundException;
import ctu.edu.blogAPI.mapper.BlogsMapper;
import ctu.edu.blogAPI.repository.BlogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static ctu.edu.blogAPI.constants.BlogsConstants.*;
import static ctu.edu.blogAPI.constants.CloudinaryConstrants.*;
import static ctu.edu.blogAPI.constants.UserConstants.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlogService {

    private final BlogRepository blogRepository;

    private final CloudinaryService cloudinaryService;

    private final UserService userService;

    private final BlogsMapper blogsMapper;

    public BlogCreateResponse initBlog(BlogCreateRequest request) {
        List<MultipartFile> files = request.getFiles() != null ? request.getFiles() : List.of();

        FileResult fileResult = uploadFile(files);

        UserResponse currentUser = userService.getUser(request.getUserId());

        UserInfo userInfo = UserInfo.builder()
                .username(currentUser.getUsername())
                .userAvatarUrl(currentUser.getUserAvatarUrl())
                .build();

        Blog blog = blogsMapper.toBlog(request);

        blog.setUserId(new ObjectId(currentUser.getId()));
        blog.setAuthor(userInfo);
        blog.setCommentsCount(0L);
        blog.setLikesCount(0L);
        blog.setSharesCount(0L);
        blog.setComments(new ArrayList<>());
        blog.setLikedUserIds(new HashSet<>());
        blog.setImageContentUrls(fileResult.getSuccessUrls());
        blog.setCreatedAt(Instant.now());
        blog.setUpdatedAt(Instant.now());

        Blog saved = blogRepository.save(blog);

        return BlogCreateResponse.builder()
                .blogId(saved.getId().toString())
                .successUrls(saved.getImageContentUrls())
                .failedFiles(fileResult.getFailedFiles())
                .build();
    }

    public List<BlogDTO> getAllBlogsByUser(String userId) {
        if (!ObjectId.isValid(userId)) {
            throw new IllegalArgumentException(ERROR_INVALID_USER + ": " + userId);
        }

        List<Blog> blogs = blogRepository.findByUserId(new ObjectId(userId));
        return blogs.stream()
                .map(blogsMapper::toBlogDTO)
                .toList();
    }

    public List<BlogDTO> getAllPublishedBlogs() {
        List<Blog> blogs = blogRepository.findByPublishedTrue();
        return blogs.stream().map(blogsMapper::toBlogDTO)
                .toList();
    }

    public List<BlogDTO> getAllPublicBlogByUserId(String userId) {
        List<Blog> blogs = blogRepository.findByUserIdAndPublishedTrue(new ObjectId(userId));
        return blogs.stream().map(blogsMapper::toBlogDTO).toList();
    }

    public BlogDTO getBlogDetails(String blogId) {
        Blog blog = findBlogById(blogId);
        return blogsMapper.toBlogDTO(blog);
    }

    public BlogAccessResponse updateAccess(BlogAccessRequest request) {
        Blog blog = blogRepository.findById(new ObjectId(request.getBlogId()))
                .orElseThrow(() -> new BlogNotFoundException(ERROR_BLOG_NOT_FOUND));

        blog.setPublished(request.isPublished());
        blog.setUpdatedAt(Instant.now());
        blogRepository.save(blog);

        return blogsMapper.toBlogAccessResponse(blog);
    }

    @Transactional
    public void deleteBlog(String blogId) {
        Blog blog = blogRepository.findById(new ObjectId(blogId))
                .orElseThrow(() -> new BlogNotFoundException(ERROR_BLOG_NOT_FOUND));

        List<String> files = blog.getImageContentUrls() != null ? blog.getImageContentUrls() : List.of();

        if (!files.isEmpty()) {
            List<String> fileResult = deleteFile(files);
            if (!fileResult.isEmpty()) {
                log.warn(ERROR_DELETE_FILE_IN_BLOGS,
                        fileResult.size(), blogId, fileResult);
            }
        }

        blogRepository.delete(blog);
    }

    public BlogUpdateResponse updateBlog(BlogUpdateRequest request) throws IOException {
        Blog blog = blogRepository.findById(new ObjectId(request.getBlogId()))
                .orElseThrow(() -> new BlogNotFoundException(ERROR_BLOG_NOT_FOUND));

        boolean updated = false;

        if (request.getContent() != null) {
            blog.setContent(request.getContent());
            updated = true;
        }

        if (request.getPublished() != null) {
            blog.setPublished(request.getPublished());
            updated = true;
        }

        List<String> currentImages = blog.getImageContentUrls() != null ? new ArrayList<>(blog.getImageContentUrls())
                : new ArrayList<>();
        List<String> failDeleteUrl = new ArrayList<>();

        if (request.getRemoveImagesUrl() != null && !request.getRemoveImagesUrl().isEmpty()) {
            List<String> removeUrls = new ArrayList<>(request.getRemoveImagesUrl());
            currentImages.removeAll(removeUrls);

            failDeleteUrl = deleteFile(removeUrls);
            updated = true;
        }

        FileResult fileResult = new FileResult();

        if (request.getNewImages() != null && request.getNewImages().length > 0) {
            List<MultipartFile> newFiles = Arrays.stream(request.getNewImages())
                    .filter(f -> f != null && !f.isEmpty())
                    .collect(Collectors.toList());

            if (!newFiles.isEmpty()) {
                fileResult = uploadFile(newFiles);
                currentImages.addAll(fileResult.getSuccessUrls());
                updated = true;
            }
        }

        blog.setImageContentUrls(currentImages);

        if (updated || !failDeleteUrl.isEmpty() || !fileResult.getSuccessUrls().isEmpty()) {
            blog.setUpdatedAt(Instant.now());
        }

        blogRepository.save(blog);
        return BlogUpdateResponse.builder()
                .blogId(blog.getId().toString())
                .content(blog.getContent())
                .successUrls(blog.getImageContentUrls())
                .failedDeleteFiles(failDeleteUrl)
                .failedUploadFiles(fileResult.getFailedFiles())
                .published(blog.isPublished())
                .updatedAt(blog.getUpdatedAt())
                .build();
    }

    public BlogLikeResponse toggleLike(String blogId, BlogLikeRequest request) {
        if (request == null || request.getUserId() == null || request.getUserId().isBlank()) {
            throw new IllegalArgumentException(ERROR_INVALID_USER);
        }

        if (!ObjectId.isValid(request.getUserId())) {
            throw new IllegalArgumentException(ERROR_INVALID_USER + ": " + request.getUserId());
        }

        userService.findUserEntityById(request.getUserId());
        Blog blog = findBlogById(blogId);

        Set<String> likedUserIds = blog.getLikedUserIds() != null
                ? new HashSet<>(blog.getLikedUserIds())
                : new HashSet<>();

        boolean liked;
        long currentLikes = blog.getLikesCount() != null ? blog.getLikesCount() : 0L;

        if (likedUserIds.contains(request.getUserId())) {
            likedUserIds.remove(request.getUserId());
            blog.setLikesCount(Math.max(0L, currentLikes - 1));
            liked = false;
        } else {
            likedUserIds.add(request.getUserId());
            blog.setLikesCount(currentLikes + 1);
            liked = true;
        }

        blog.setLikedUserIds(likedUserIds);
        blog.setUpdatedAt(Instant.now());
        blogRepository.save(blog);

        return BlogLikeResponse.builder()
                .blogId(blog.getId().toHexString())
                .userId(request.getUserId())
                .liked(liked)
                .likesCount(blog.getLikesCount())
                .message(liked ? "Liked blog successfully" : "Unliked blog successfully")
                .build();
    }

    public List<CommentDTO> getCommentsByBlog(String blogId) {
        Blog blog = findBlogById(blogId);

        List<Comment> comments = blog.getComments() != null ? blog.getComments() : List.of();

        return comments.stream()
                .map(this::toCommentDTO)
                .toList();
    }

    public BlogCommentResponse addComment(String blogId, BlogCommentRequest request) {
        String userId = validateCommentUser(request != null ? request.getUserId() : null);
        String content = validateCommentContent(request != null ? request.getContent() : null);

        Blog blog = findBlogById(blogId);
        User user = userService.findUserEntityById(userId);

        Comment comment = buildComment(user, content);

        List<Comment> comments = blog.getComments() != null
                ? new ArrayList<>(blog.getComments())
                : new ArrayList<>();

        comments.add(comment);
        blog.setComments(comments);
        blog.setCommentsCount(countAllComments(comments));
        blog.setUpdatedAt(Instant.now());
        blogRepository.save(blog);

        return BlogCommentResponse.builder()
                .blogId(blog.getId().toHexString())
                .commentsCount(blog.getCommentsCount())
                .comment(toCommentDTO(comment))
                .message("Comment added successfully")
                .build();
    }

    public CommentReplyResponse addReply(String blogId, String commentId, CommentReplyRequest request) {
        String userId = validateCommentUser(request != null ? request.getUserId() : null);
        String content = validateCommentContent(request != null ? request.getContent() : null);

        Blog blog = findBlogById(blogId);
        User user = userService.findUserEntityById(userId);
        Comment reply = buildComment(user, content);

        List<Comment> comments = blog.getComments() != null
                ? new ArrayList<>(blog.getComments())
                : new ArrayList<>();

        Comment parentComment = findCommentById(comments, commentId);
        if (parentComment == null) {
            throw new IllegalArgumentException("Comment not found: " + commentId);
        }

        List<Comment> replies = parentComment.getReplies() != null
                ? new ArrayList<>(parentComment.getReplies())
                : new ArrayList<>();
        replies.add(reply);
        parentComment.setReplies(replies);

        blog.setComments(comments);
        blog.setCommentsCount(countAllComments(comments));
        blog.setUpdatedAt(Instant.now());
        blogRepository.save(blog);

        return CommentReplyResponse.builder()
                .blogId(blog.getId().toHexString())
                .parentCommentId(commentId)
                .commentsCount(blog.getCommentsCount())
                .reply(toCommentDTO(reply))
                .message("Reply added successfully")
                .build();
    }

    public CommentLikeResponse toggleCommentLike(String blogId, String commentId, CommentLikeRequest request) {
        String userId = validateCommentUser(request != null ? request.getUserId() : null);

        Blog blog = findBlogById(blogId);
        List<Comment> comments = blog.getComments() != null
                ? new ArrayList<>(blog.getComments())
                : new ArrayList<>();

        Comment targetComment = findCommentById(comments, commentId);
        if (targetComment == null) {
            throw new IllegalArgumentException("Comment not found: " + commentId);
        }

        Set<String> likedUserIds = targetComment.getLikedUserIds() != null
                ? new HashSet<>(targetComment.getLikedUserIds())
                : new HashSet<>();

        boolean liked;
        long currentLikes = targetComment.getLikesCount() != null ? targetComment.getLikesCount() : 0L;

        if (likedUserIds.contains(userId)) {
            likedUserIds.remove(userId);
            targetComment.setLikesCount(Math.max(0L, currentLikes - 1));
            liked = false;
        } else {
            likedUserIds.add(userId);
            targetComment.setLikesCount(currentLikes + 1);
            liked = true;
        }

        targetComment.setLikedUserIds(likedUserIds);
        blog.setComments(comments);
        blog.setUpdatedAt(Instant.now());
        blogRepository.save(blog);

        return CommentLikeResponse.builder()
                .blogId(blog.getId().toHexString())
                .commentId(commentId)
                .userId(userId)
                .liked(liked)
                .likesCount(targetComment.getLikesCount())
                .message(liked ? "Liked comment successfully" : "Unliked comment successfully")
                .build();
    }

    public BlogShareResponse shareBlog(String blogId, BlogShareRequest request) {
        if (!ObjectId.isValid(blogId)) {
            throw new IllegalArgumentException(ERROR_INVALID_BLOG + ": " + blogId);
        }

        if (request == null || request.getUserId() == null || request.getUserId().isBlank()) {
            throw new IllegalArgumentException(ERROR_INVALID_USER);
        }

        if (!ObjectId.isValid(request.getUserId())) {
            throw new IllegalArgumentException(ERROR_INVALID_USER + ": " + request.getUserId());
        }

        Blog blog = blogRepository.findById(new ObjectId(blogId))
                .orElseThrow(() -> new BlogNotFoundException(ERROR_BLOG_NOT_FOUND));

        User user = userService.findUserEntityById(request.getUserId());

        List<SharedBlog> sharedBlogs = user.getSharedBlogs() != null ? user.getSharedBlogs() : new ArrayList<>();

        boolean alreadyShared = sharedBlogs.stream()
                .anyMatch(sharedBlog -> blog.getId().toHexString().equals(sharedBlog.getBlogId()));

        if (alreadyShared) {
            throw new RuntimeException("You already shared this blog");
        }

        Instant sharedAt = Instant.now();

        SharedBlog sharedBlog = SharedBlog.builder()
                .blogId(blog.getId().toHexString())
                .originalUserId(blog.getUserId() != null ? blog.getUserId().toHexString() : null)
                .author(blog.getAuthor())
                .content(blog.getContent())
                .imageContentUrls(blog.getImageContentUrls() != null ? new ArrayList<>(blog.getImageContentUrls())
                        : new ArrayList<>())
                .published(blog.isPublished())
                .originalCreatedAt(blog.getCreatedAt())
                .sharedAt(sharedAt)
                .build();

        sharedBlogs.add(0, sharedBlog);
        user.setSharedBlogs(sharedBlogs);

        Long currentSharesCount = blog.getSharesCount() != null ? blog.getSharesCount() : 0L;
        blog.setSharesCount(currentSharesCount + 1);
        blog.setUpdatedAt(sharedAt);

        userService.saveUser(user);
        blogRepository.save(blog);

        return BlogShareResponse.builder()
                .blogId(blog.getId().toHexString())
                .userId(user.getId())
                .sharesCount(blog.getSharesCount())
                .totalSharedBlogs((long) sharedBlogs.size())
                .sharedAt(sharedAt)
                .message("Blog shared successfully")
                .build();
    }


    public String removeSharedBlog(String userId, String blogId) {
        if (!ObjectId.isValid(blogId)) {
            throw new IllegalArgumentException(ERROR_INVALID_BLOG + ": " + blogId);
        }

        User user = userService.findUserEntityById(userId);
        List<SharedBlog> sharedBlogs = user.getSharedBlogs() != null
                ? new ArrayList<>(user.getSharedBlogs())
                : new ArrayList<>();

        boolean removed = sharedBlogs.removeIf(sharedBlog -> blogId.equals(sharedBlog.getBlogId()));
        if (!removed) {
            throw new IllegalArgumentException("Shared blog not found: " + blogId);
        }

        user.setSharedBlogs(sharedBlogs);
        userService.saveUser(user);

        Blog blog = findBlogById(blogId);
        long currentShares = blog.getSharesCount() != null ? blog.getSharesCount() : 0L;
        blog.setSharesCount(Math.max(0L, currentShares - 1));
        blog.setUpdatedAt(Instant.now());
        blogRepository.save(blog);

        return "Removed shared blog successfully";
    }

    private FileResult uploadFile(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return FileResult.builder()
                    .successUrls(new ArrayList<>())
                    .failedFiles(new ArrayList<>())
                    .build();
        }
        return cloudinaryService.uploadFiles(files);
    }

    private List<String> deleteFile(List<String> files) {
        List<String> failedUrls = new ArrayList<>();
        if (files == null || files.isEmpty()) {
            return failedUrls;
        }

        for (String file : files) {
            try {
                boolean deleted = cloudinaryService.deleteFile(file);
                if (!deleted) {
                    failedUrls.add(file);
                }
            } catch (IOException e) {
                log.warn("Failed to delete cloudinary file: {}", file, e);
                failedUrls.add(file);
            }
        }
        return failedUrls;
    }
    public List<SharedBlogDTO> getSharedBlogsByUser(String userId) {
        if (!ObjectId.isValid(userId)) {
            throw new IllegalArgumentException(ERROR_INVALID_USER + ": " + userId);
        }

        User user = userService.findUserEntityById(userId);

        List<SharedBlog> sharedBlogs = user.getSharedBlogs() != null ? user.getSharedBlogs() : List.of();

        return sharedBlogs.stream()
                .map(sharedBlog -> {
                    Blog sourceBlog = null;

                    if (sharedBlog.getBlogId() != null && ObjectId.isValid(sharedBlog.getBlogId())) {
                        sourceBlog = blogRepository.findById(new ObjectId(sharedBlog.getBlogId())).orElse(null);
                    }

                    return SharedBlogDTO.builder()
                            .blogId(sharedBlog.getBlogId())
                            .originalUserId(sharedBlog.getOriginalUserId())
                            .username(sharedBlog.getAuthor() != null ? sharedBlog.getAuthor().getUsername() : null)
                            .userAvatarUrl(
                                    sharedBlog.getAuthor() != null ? sharedBlog.getAuthor().getUserAvatarUrl() : null)
                            .content(sharedBlog.getContent())
                            .imageContentUrls(sharedBlog.getImageContentUrls())
                            .published(sharedBlog.isPublished())
                            .originalCreatedAt(sharedBlog.getOriginalCreatedAt())
                            .likesCount(sourceBlog != null && sourceBlog.getLikesCount() != null ? sourceBlog.getLikesCount() : 0L)
                            .commentsCount(sourceBlog != null && sourceBlog.getCommentsCount() != null ? sourceBlog.getCommentsCount() : 0L)
                            .sharesCount(sourceBlog != null && sourceBlog.getSharesCount() != null ? sourceBlog.getSharesCount() : 0L)
                            .sharedAt(sharedBlog.getSharedAt())
                            .build();
                })
                .toList();
    }

    private Blog findBlogById(String blogId) {
        if (!ObjectId.isValid(blogId)) {
            throw new IllegalArgumentException(ERROR_INVALID_BLOG + ": " + blogId);
        }

        return blogRepository.findById(new ObjectId(blogId))
                .orElseThrow(() -> new BlogNotFoundException(ERROR_BLOG_NOT_FOUND));
    }

    private Comment buildComment(User user, String content) {
        UserInfo userInfo = UserInfo.builder()
                .username(user.getUsername())
                .userAvatarUrl(user.getUserAvatarUrl())
                .build();

        return Comment.builder()
                .id(new ObjectId().toHexString())
                .userId(user.getId())
                .author(userInfo)
                .content(content)
                .likesCount(0L)
                .likedUserIds(new HashSet<>())
                .replies(new ArrayList<>())
                .createdAt(Instant.now())
                .build();
    }

    private String validateCommentUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException(ERROR_INVALID_USER);
        }

        if (!ObjectId.isValid(userId)) {
            throw new IllegalArgumentException(ERROR_INVALID_USER + ": " + userId);
        }

        userService.findUserEntityById(userId);
        return userId;
    }

    private String validateCommentContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Comment content is empty");
        }

        return content.trim();
    }

    private long countAllComments(List<Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            return 0L;
        }

        long total = 0L;
        for (Comment comment : comments) {
            total += 1;
            total += countAllComments(comment.getReplies());
        }
        return total;
    }

    private Comment findCommentById(List<Comment> comments, String commentId) {
        if (comments == null || comments.isEmpty()) {
            return null;
        }

        for (Comment comment : comments) {
            if (commentId.equals(comment.getId())) {
                return comment;
            }

            Comment nested = findCommentById(comment.getReplies(), commentId);
            if (nested != null) {
                return nested;
            }
        }

        return null;
    }

    private CommentDTO toCommentDTO(Comment comment) {
        List<CommentDTO> replies = comment.getReplies() != null
                ? comment.getReplies().stream().map(this::toCommentDTO).toList()
                : List.of();

        return CommentDTO.builder()
                .id(comment.getId())
                .userId(comment.getUserId())
                .username(comment.getAuthor() != null ? comment.getAuthor().getUsername() : null)
                .userAvatarUrl(comment.getAuthor() != null ? comment.getAuthor().getUserAvatarUrl() : null)
                .content(comment.getContent())
                .likesCount(comment.getLikesCount() != null ? comment.getLikesCount() : 0L)
                .likedUserIds(comment.getLikedUserIds() != null ? new HashSet<>(comment.getLikedUserIds()) : Set.of())
                .replies(replies)
                .createdAt(comment.getCreatedAt())
                .build();
    }
}
