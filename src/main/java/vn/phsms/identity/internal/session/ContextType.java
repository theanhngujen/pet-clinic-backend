package vn.phsms.identity.internal.session;

/** The one active context of a session (SDS 06 §2.4); the database allows the same three values. */
public enum ContextType { OWNER, STAFF, PLATFORM }
