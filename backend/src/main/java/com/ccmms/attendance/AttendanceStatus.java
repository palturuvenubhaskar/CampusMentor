package com.ccmms.attendance;

/**
 * Constrained daily attendance statuses (D-01).
 * Not Marked has no attendance_record row and is represented as null / "-".
 */
public enum AttendanceStatus {
    P,
    A,
    L,
    H
}
