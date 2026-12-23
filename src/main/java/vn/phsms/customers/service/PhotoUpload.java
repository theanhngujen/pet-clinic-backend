package vn.phsms.customers.service;

import java.net.URI;
import java.util.UUID;

/** A photo a client may upload for a Pet, and the URL to upload it to. */
public record PhotoUpload(UUID photoId, URI uploadUrl) {}
