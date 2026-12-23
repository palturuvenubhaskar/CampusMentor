<#
.SYNOPSIS
Seeds synthetic, anonymized pilot/demo records through the live CCMMS backend API.

.DESCRIPTION
Requires an already-booted backend on BaseUrl and an existing Admin account
(created via BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD). Never stores
or commits real student data or production credentials.
#>
param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$AdminUsername = $(if ($env:BOOTSTRAP_ADMIN_USERNAME) { $env:BOOTSTRAP_ADMIN_USERNAME } else { 'admin' }),
    [string]$AdminPassword = $(if ($env:BOOTSTRAP_ADMIN_PASSWORD) { $env:BOOTSTRAP_ADMIN_PASSWORD } else { '' })
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($AdminPassword)) {
    throw 'Pass -AdminPassword or set BOOTSTRAP_ADMIN_PASSWORD before running seed-demo-data.ps1.'
}

$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [object]$Body = $null
    )
    $csrf = ($session.Cookies.GetCookies($BaseUrl) | Where-Object { $_.Name -eq 'XSRF-TOKEN' } | Select-Object -First 1).Value
    $headers = @{}
    if ($csrf) { $headers['X-XSRF-TOKEN'] = $csrf }
    $params = @{
        Uri = "$BaseUrl/api$Path"
        Method = $Method
        WebSession = $session
        Headers = $headers
        ContentType = 'application/json'
    }
    if ($null -ne $Body) {
        $params['Body'] = ($Body | ConvertTo-Json -Depth 6)
    }
    return Invoke-RestMethod @params
}

$null = Invoke-Api -Method 'GET' -Path '/auth/csrf'
$null = Invoke-Api -Method 'POST' -Path '/auth/login' -Body @{
    username = $AdminUsername
    password = $AdminPassword
}

$existingDepts = Invoke-Api -Method 'GET' -Path '/admin/departments'
if ($existingDepts | Where-Object { $_.code -eq 'CSE' }) {
    Write-Host 'Synthetic pilot data (department CSE) already exists; skipping seed.'
    exit 0
}

$dept = Invoke-Api -Method 'POST' -Path '/admin/departments' -Body @{ code = 'CSE'; name = 'Computer Science' }
$branch = Invoke-Api -Method 'POST' -Path '/admin/branches' -Body @{
    departmentId = $dept.id; code = 'CSE'; name = 'B.Tech Computer Science'
}
$year = Invoke-Api -Method 'POST' -Path '/admin/academic-years' -Body @{
    name = '2026-27'; startDate = '2026-06-01'; endDate = '2027-05-31'
}
$sem = Invoke-Api -Method 'POST' -Path '/admin/semesters' -Body @{
    academicYearId = $year.id; number = 3
}
$batch = Invoke-Api -Method 'POST' -Path '/admin/batches' -Body @{
    name = 'Batch 2025-29'; startYear = 2025; endYear = 2029
}
$section = Invoke-Api -Method 'POST' -Path '/admin/sections' -Body @{
    branchId = $branch.id; yearOfStudy = 2; name = 'A'
}
$classSection = Invoke-Api -Method 'POST' -Path '/admin/classes' -Body @{
    sectionId = $section.id; semesterId = $sem.id; batchId = $batch.id; name = 'CSE-2A (Pilot)'
}
$null = Invoke-Api -Method 'POST' -Path '/admin/subjects' -Body @{
    code = 'CS301'; name = 'Data Structures'; departmentId = $dept.id; credits = 4
}

$hod = Invoke-Api -Method 'POST' -Path '/admin/users' -Body @{
    username = 'pilot.hod.cse'
    fullName = 'Dr. Kavita Pilot (HOD)'
    email = 'hod.cse@pilot.edu'
    role = 'HOD'
    employeeCode = 'FAC-PILOT-01'
    designation = 'Head of Department'
    departmentId = $dept.id
}
$mentor = Invoke-Api -Method 'POST' -Path '/admin/users' -Body @{
    username = 'pilot.mentor.2a'
    fullName = 'Prof. Arjun Pilot (Mentor)'
    email = 'mentor.2a@pilot.edu'
    role = 'CLASS_MENTOR'
    employeeCode = 'FAC-PILOT-02'
    designation = 'Assistant Professor'
    departmentId = $dept.id
}
$null = Invoke-Api -Method 'PUT' -Path "/admin/departments/$($dept.id)/hod" -Body @{ hodUserId = $hod.user.id }
$null = Invoke-Api -Method 'PUT' -Path "/admin/classes/$($classSection.id)/mentor" -Body @{ mentorUserId = $mentor.user.id }

$syntheticStudents = @(
    @{ username = 'pilot.stu.01'; adm = 'PILOT-25-001'; roll = '25CSE001'; name = 'Aarav Demo'; dob = '2007-03-14'; email = 'aarav.demo@pilot.edu'; phone = '9000000001'; guardian = 'Rajesh Demo' },
    @{ username = 'pilot.stu.02'; adm = 'PILOT-25-002'; roll = '25CSE002'; name = 'Diya Sample'; dob = '2007-07-22'; email = 'diya.sample@pilot.edu'; phone = '9000000002'; guardian = 'Lakshmi Sample' },
    @{ username = 'pilot.stu.03'; adm = 'PILOT-25-003'; roll = '25CSE003'; name = 'Rohan Example'; dob = '2007-11-05'; email = 'rohan.example@pilot.edu'; phone = '9000000003'; guardian = 'Suresh Example' }
)

foreach ($s in $syntheticStudents) {
    $created = Invoke-Api -Method 'POST' -Path '/admin/students' -Body @{
        username = $s.username
        admissionNumber = $s.adm
        fullName = $s.name
        classSectionId = $classSection.id
        rollNumber = $s.roll
        dateOfBirth = $s.dob
        gender = 'Unspecified'
        phone = $s.phone
        email = $s.email
        address = 'Pilot Campus Block'
        guardianName = $s.guardian
        guardianRelationship = 'Parent'
        guardianPhone = '9000000099'
        guardianEmail = 'guardian@pilot.edu'
    }
    Write-Output "Created synthetic student $($s.name) (username: $($s.username), temporary password: $($created.temporaryPassword))"
}

Write-Output "Created synthetic HOD $($hod.user.username) (temporary password: $($hod.temporaryPassword))"
Write-Output "Created synthetic Mentor $($mentor.user.username) (temporary password: $($mentor.temporaryPassword))"
Write-Output 'Pilot synthetic seed complete.'
