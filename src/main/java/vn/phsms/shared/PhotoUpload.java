package vn.phsms.shared;

import java.net.URI;
import java.util.UUID;

/** A photo a client may upload for a record, and the URL to upload it to. */
public record PhotoUpload(UUID photoId, URI uploadUrl) {}
