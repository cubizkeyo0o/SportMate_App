package com.sportmate.app.data.remote.mapper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.sportmate.app.data.remote.UtcTimestamps;
import com.sportmate.app.data.remote.dto.BookingResponseDto;
import com.sportmate.app.data.remote.dto.CourtAvailabilityResponseDto;
import com.sportmate.app.data.remote.dto.CourtOwnerResponseDto;
import com.sportmate.app.data.remote.dto.ManagedCourtResponseDto;
import com.sportmate.app.data.remote.dto.ManagedCourtUnitResponseDto;
import com.sportmate.app.data.remote.dto.ManagedOperatingHourResponseDto;
import com.sportmate.app.data.remote.dto.PlayRequestPageResponseDto;
import com.sportmate.app.data.remote.dto.PlayRequestParticipantResponseDto;
import com.sportmate.app.data.remote.dto.PlayRequestResponseDto;
import com.sportmate.app.data.remote.dto.PricePeriodResponseDto;
import com.sportmate.app.data.remote.dto.DiscoveredCourtResponseDto;
import com.sportmate.app.data.remote.dto.DiscoveredCourtUnitResponseDto;
import com.sportmate.app.data.remote.dto.MediaResponseDto;
import com.sportmate.app.data.remote.dto.DiscoveredOperatingHourResponseDto;
import com.sportmate.app.data.remote.dto.SportResponseDto;
import com.sportmate.app.data.remote.dto.SportSummaryResponseDto;
import com.sportmate.app.data.remote.dto.UserResponseDto;
import com.sportmate.app.data.remote.dto.UserSportProfileResponseDto;
import com.sportmate.app.domain.model.Booking;
import com.sportmate.app.domain.model.BookingStatus;
import com.sportmate.app.domain.model.Court;
import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtMedia;
import com.sportmate.app.domain.model.CourtOwner;
import com.sportmate.app.domain.model.CourtUnitSlots;
import com.sportmate.app.domain.model.CourtUnit;
import com.sportmate.app.domain.model.CourtStatus;
import com.sportmate.app.domain.model.ManagedCourt;
import com.sportmate.app.domain.model.ManagedCourtUnit;
import com.sportmate.app.domain.model.ManagedOperatingHour;
import com.sportmate.app.domain.model.ManagedPricePeriod;
import com.sportmate.app.domain.model.MediaKind;
import com.sportmate.app.domain.model.OperatingHour;
import com.sportmate.app.domain.model.ParticipantStatus;
import com.sportmate.app.domain.model.PlayRequest;
import com.sportmate.app.domain.model.PlayRequestPage;
import com.sportmate.app.domain.model.PlayRequestParticipant;
import com.sportmate.app.domain.model.PlayRequestStatus;
import com.sportmate.app.domain.model.PricePeriod;
import com.sportmate.app.domain.model.SkillLevel;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.SlotStatus;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.domain.model.User;
import com.sportmate.app.domain.model.UserSportProfile;
import com.sportmate.app.domain.model.UserRole;
import com.sportmate.app.domain.model.UserStatus;
import com.sportmate.app.domain.model.Weekday;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * DTO to domain model mapping. Missing required fields throw {@link IllegalStateException}, which
 * {@link com.sportmate.app.data.remote.ApiCallExecutor} reports as an unreadable response.
 */
public final class DtoMapper {
    // Court-local wall-clock time as the backend formats it; 24:00 is not a valid value.
    private static final Pattern LOCAL_TIME = Pattern.compile("^([01][0-9]|2[0-3]):[0-5][0-9]$");
    private static final Pattern LOCAL_DATE = Pattern.compile("^[0-9]{4}-[0-9]{2}-[0-9]{2}$");

    private DtoMapper() {
    }

    @NonNull
    public static User toUser(@Nullable UserResponseDto dto) {
        if (dto == null) {
            throw new IllegalStateException("user is missing");
        }
        return new User(
                required(dto.id, "id"),
                required(dto.email, "email"),
                required(dto.displayName, "display_name"),
                dto.phone,
                toUserStatus(dto.status),
                toUserRole(dto.role));
    }

    @NonNull
    public static List<Sport> toSports(@NonNull List<SportResponseDto> dtos) {
        List<Sport> sports = new ArrayList<>(dtos.size());
        for (SportResponseDto dto : dtos) {
            sports.add(toSport(dto));
        }
        return Collections.unmodifiableList(sports);
    }

    @NonNull
    public static Sport toSport(@Nullable SportResponseDto dto) {
        if (dto == null) {
            throw new IllegalStateException("sport is missing");
        }
        return new Sport(
                required(dto.id, "id"),
                required(dto.name, "name"),
                required(dto.slug, "slug"));
    }

    @NonNull
    public static List<UserSportProfile> toUserSportProfiles(@NonNull List<UserSportProfileResponseDto> dtos) {
        List<UserSportProfile> profiles = new ArrayList<>(dtos.size());
        for (UserSportProfileResponseDto dto : dtos) {
            profiles.add(toUserSportProfile(dto));
        }
        return Collections.unmodifiableList(profiles);
    }

    @NonNull
    public static UserSportProfile toUserSportProfile(@Nullable UserSportProfileResponseDto dto) {
        if (dto == null) {
            throw new IllegalStateException("sport profile is missing");
        }
        SportSummaryResponseDto sport = dto.sport;
        if (sport == null || sport.isActive == null) {
            throw new IllegalStateException("sport is missing");
        }
        return new UserSportProfile(
                new Sport(required(sport.id, "sport.id"), required(sport.name, "sport.name"), required(sport.slug, "sport.slug")),
                sport.isActive,
                toSkillLevel(dto.skillLevel));
    }

    /** SkillLevel values are serialized as snake_case names; they are stable on the backend. */
    @NonNull
    public static SkillLevel toSkillLevel(@Nullable String value) {
        if (value != null) {
            for (SkillLevel level : SkillLevel.values()) {
                if (toApiValue(level).equals(value)) {
                    return level;
                }
            }
        }
        throw new IllegalStateException("unknown skill level");
    }

    @NonNull
    public static String toApiValue(@NonNull SkillLevel level) {
        switch (level) {
            case BEGINNER:
                return "beginner";
            case ELEMENTARY:
                return "elementary";
            case INTERMEDIATE:
                return "intermediate";
            case ADVANCED:
                return "advanced";
            case EXPERT:
                return "expert";
            default:
                throw new IllegalArgumentException("unmapped skill level");
        }
    }

    @NonNull
    public static PlayRequestPage toPlayRequestPage(@Nullable PlayRequestPageResponseDto dto) {
        if (dto == null || dto.items == null || dto.page == null || dto.pageSize == null || dto.totalCount == null) {
            throw new IllegalStateException("play request page is incomplete");
        }
        List<PlayRequest> items = new ArrayList<>(dto.items.size());
        for (PlayRequestResponseDto item : dto.items) {
            items.add(toPlayRequest(item));
        }
        return new PlayRequestPage(items, dto.page, dto.pageSize, dto.totalCount);
    }

    @NonNull
    public static PlayRequest toPlayRequest(@Nullable PlayRequestResponseDto dto) {
        if (dto == null || dto.host == null || dto.spotsNeeded == null || dto.acceptedCount == null) {
            throw new IllegalStateException("play request is incomplete");
        }
        List<PlayRequestParticipant> participants = new ArrayList<>();
        if (dto.participants != null) {
            for (PlayRequestParticipantResponseDto participant : dto.participants) {
                participants.add(toPlayRequestParticipant(participant));
            }
        }
        return new PlayRequest(
                required(dto.id, "id"),
                required(dto.sportId, "sport_id"),
                required(dto.sportName, "sport_name"),
                required(dto.sportSlug, "sport_slug"),
                required(dto.title, "title"),
                dto.description,
                UtcTimestamps.parseDateTimeOffset(dto.startsAtUtc),
                UtcTimestamps.parseDateTimeOffset(dto.endsAtUtc),
                dto.spotsNeeded,
                dto.acceptedCount,
                dto.locationName,
                nullableSkillLevel(dto.minSkillLevel),
                nullableSkillLevel(dto.maxSkillLevel),
                toPlayRequestStatus(dto.status),
                required(dto.host.displayName, "host.display_name"),
                nullableSkillLevel(dto.host.skillLevel),
                nullableParticipantStatus(dto.myParticipantStatus),
                participants,
                dto.latitude,
                dto.longitude,
                UtcTimestamps.parseDateTimeOffset(dto.createdAtUtc),
                UtcTimestamps.parseDateTimeOffset(dto.updatedAtUtc));
    }

    @NonNull
    public static List<PlayRequestParticipant> toPlayRequestParticipants(
            @NonNull List<PlayRequestParticipantResponseDto> dtos) {
        List<PlayRequestParticipant> participants = new ArrayList<>(dtos.size());
        for (PlayRequestParticipantResponseDto dto : dtos) {
            participants.add(toPlayRequestParticipant(dto));
        }
        return Collections.unmodifiableList(participants);
    }

    @NonNull
    private static PlayRequestParticipant toPlayRequestParticipant(@Nullable PlayRequestParticipantResponseDto dto) {
        if (dto == null) {
            throw new IllegalStateException("play request participant is missing");
        }
        return new PlayRequestParticipant(
                required(dto.id, "participant.id"),
                required(dto.displayName, "participant.display_name"),
                nullableSkillLevel(dto.skillLevel),
                toParticipantStatus(dto.status),
                UtcTimestamps.parseDateTimeOffset(dto.requestedAtUtc));
    }

    @Nullable
    private static SkillLevel nullableSkillLevel(@Nullable String value) {
        return value == null ? null : toSkillLevel(value);
    }

    @Nullable
    private static ParticipantStatus nullableParticipantStatus(@Nullable String value) {
        return value == null ? null : toParticipantStatus(value);
    }

    @NonNull
    private static PlayRequestStatus toPlayRequestStatus(@Nullable String value) {
        if ("open".equals(value)) return PlayRequestStatus.OPEN;
        if ("full".equals(value)) return PlayRequestStatus.FULL;
        if ("cancelled".equals(value)) return PlayRequestStatus.CANCELLED;
        if ("completed".equals(value)) return PlayRequestStatus.COMPLETED;
        return PlayRequestStatus.UNKNOWN;
    }

    @NonNull
    private static ParticipantStatus toParticipantStatus(@Nullable String value) {
        if ("pending".equals(value)) return ParticipantStatus.PENDING;
        if ("accepted".equals(value)) return ParticipantStatus.ACCEPTED;
        if ("rejected".equals(value)) return ParticipantStatus.REJECTED;
        if ("withdrawn".equals(value)) return ParticipantStatus.WITHDRAWN;
        return ParticipantStatus.UNKNOWN;
    }

    @NonNull
    public static List<Court> toCourts(@NonNull List<DiscoveredCourtResponseDto> dtos) {
        List<Court> courts = new ArrayList<>(dtos.size());
        for (DiscoveredCourtResponseDto dto : dtos) {
            courts.add(toCourt(dto));
        }
        return Collections.unmodifiableList(courts);
    }

    @NonNull
    public static Court toCourt(@Nullable DiscoveredCourtResponseDto dto) {
        if (dto == null || dto.latitude == null || dto.longitude == null) {
            throw new IllegalStateException("court is incomplete");
        }
        return new Court(
                required(dto.id, "id"),
                required(dto.name, "name"),
                dto.description,
                required(dto.address, "address"),
                required(dto.city, "city"),
                dto.latitude,
                dto.longitude,
                required(dto.timeZoneId, "time_zone_id"),
                toCourtStatus(dto.status),
                dto.sports == null ? Collections.emptyList() : toSports(dto.sports),
                dto.media == null ? Collections.emptyList() : toMediaList(dto.media));
    }

    @NonNull
    public static List<CourtUnit> toCourtUnits(@NonNull List<DiscoveredCourtUnitResponseDto> dtos) {
        List<CourtUnit> units = new ArrayList<>(dtos.size());
        for (DiscoveredCourtUnitResponseDto dto : dtos) {
            if (dto == null || dto.pricePerHour == null) {
                throw new IllegalStateException("court unit is incomplete");
            }
            List<PricePeriod> periods = new ArrayList<>();
            if (dto.pricePeriods != null) {
                for (PricePeriodResponseDto period : dto.pricePeriods) {
                    periods.add(toPricePeriod(period));
                }
            }
            units.add(new CourtUnit(
                    required(dto.id, "id"),
                    required(dto.name, "name"),
                    toSport(dto.sport),
                    dto.pricePerHour,
                    required(dto.currency, "currency"),
                    Collections.unmodifiableList(periods),
                    dto.media == null ? Collections.emptyList() : toMediaList(dto.media)));
        }
        return Collections.unmodifiableList(units);
    }

    /** Items of a kind this app does not know are left out. */
    @NonNull
    public static List<CourtMedia> toMediaList(@NonNull List<MediaResponseDto> dtos) {
        List<CourtMedia> media = new ArrayList<>(dtos.size());
        for (MediaResponseDto dto : dtos) {
            CourtMedia item = toMedia(dto);
            if (item.getKind() != MediaKind.UNKNOWN) {
                media.add(item);
            }
        }
        return Collections.unmodifiableList(media);
    }

    @NonNull
    public static CourtMedia toMedia(@Nullable MediaResponseDto dto) {
        if (dto == null) {
            throw new IllegalStateException("media is incomplete");
        }
        MediaKind kind = "image".equals(dto.kind) ? MediaKind.IMAGE
                : "video".equals(dto.kind) ? MediaKind.VIDEO
                : MediaKind.UNKNOWN;
        return new CourtMedia(
                required(dto.id, "id"),
                dto.courtUnitId,
                kind,
                required(dto.url, "url"),
                dto.thumbnailUrl,
                dto.caption,
                dto.credit);
    }

    @NonNull
    public static PricePeriod toPricePeriod(@Nullable PricePeriodResponseDto dto) {
        if (dto == null || dto.dayOfWeek == null || dto.pricePerHour == null) {
            throw new IllegalStateException("price period is incomplete");
        }
        return new PricePeriod(
                toWeekday(dto.dayOfWeek),
                localTime(dto.startsAt, "starts_at"),
                localTime(dto.endsAt, "ends_at"),
                dto.pricePerHour);
    }

    @NonNull
    public static ManagedPricePeriod toManagedPricePeriod(@Nullable PricePeriodResponseDto dto) {
        return new ManagedPricePeriod(required(dto == null ? null : dto.id, "id"), toPricePeriod(dto));
    }

    @NonNull
    public static List<ManagedPricePeriod> toManagedPricePeriods(@NonNull List<PricePeriodResponseDto> dtos) {
        List<ManagedPricePeriod> periods = new ArrayList<>(dtos.size());
        for (PricePeriodResponseDto dto : dtos) {
            periods.add(toManagedPricePeriod(dto));
        }
        return Collections.unmodifiableList(periods);
    }

    @NonNull
    public static CourtAvailability toCourtAvailability(@Nullable CourtAvailabilityResponseDto dto) {
        if (dto == null || dto.slotMinutes == null || dto.units == null) {
            throw new IllegalStateException("availability is incomplete");
        }
        List<CourtUnitSlots> units = new ArrayList<>(dto.units.size());
        for (CourtAvailabilityResponseDto.CourtUnitSlots item : dto.units) {
            if (item == null || item.slots == null) {
                throw new IllegalStateException("court slots are incomplete");
            }
            List<Slot> slots = new ArrayList<>(item.slots.size());
            for (CourtAvailabilityResponseDto.SlotDto slot : item.slots) {
                if (slot == null || slot.pricePerHour == null) {
                    throw new IllegalStateException("slot is incomplete");
                }
                slots.add(new Slot(
                        localTime(slot.startsAt, "starts_at"),
                        localTime(slot.endsAt, "ends_at"),
                        UtcTimestamps.parse(slot.startsAtUtc),
                        UtcTimestamps.parse(slot.endsAtUtc),
                        toSlotStatus(slot.status),
                        slot.pricePerHour));
            }
            units.add(new CourtUnitSlots(
                    required(item.courtUnitId, "court_unit_id"),
                    required(item.name, "name"),
                    required(item.currency, "currency"),
                    Collections.unmodifiableList(slots)));
        }
        return new CourtAvailability(
                required(dto.date, "date"),
                toCourt(dto.court),
                toSport(dto.sport),
                dto.slotMinutes,
                Collections.unmodifiableList(units));
    }

    @NonNull
    private static SlotStatus toSlotStatus(@Nullable String value) {
        if ("free".equals(value)) return SlotStatus.FREE;
        if ("booked".equals(value)) return SlotStatus.BOOKED;
        if ("unavailable".equals(value)) return SlotStatus.UNAVAILABLE;
        return SlotStatus.UNKNOWN;
    }

    @NonNull
    public static List<OperatingHour> toOperatingHours(@NonNull List<DiscoveredOperatingHourResponseDto> dtos) {
        List<OperatingHour> hours = new ArrayList<>(dtos.size());
        for (DiscoveredOperatingHourResponseDto dto : dtos) {
            if (dto == null || dto.dayOfWeek == null) {
                throw new IllegalStateException("operating hour is incomplete");
            }
            hours.add(new OperatingHour(
                    toWeekday(dto.dayOfWeek),
                    localTime(dto.opensAt, "opens_at"),
                    localTime(dto.closesAt, "closes_at")));
        }
        return Collections.unmodifiableList(hours);
    }

    @NonNull
    public static List<ManagedCourt> toManagedCourts(@NonNull List<ManagedCourtResponseDto> dtos) {
        List<ManagedCourt> courts = new ArrayList<>(dtos.size());
        for (ManagedCourtResponseDto dto : dtos) {
            courts.add(toManagedCourt(dto));
        }
        return Collections.unmodifiableList(courts);
    }

    @NonNull
    public static ManagedCourt toManagedCourt(@Nullable ManagedCourtResponseDto dto) {
        if (dto == null || dto.latitude == null || dto.longitude == null) {
            throw new IllegalStateException("court is incomplete");
        }
        Court court = new Court(
                required(dto.id, "id"),
                required(dto.name, "name"),
                dto.description,
                required(dto.address, "address"),
                required(dto.city, "city"),
                dto.latitude,
                dto.longitude,
                required(dto.timeZoneId, "time_zone_id"),
                toCourtStatus(dto.status));
        return new ManagedCourt(court, required(dto.ownerId, "owner_id"));
    }

    @NonNull
    public static List<CourtOwner> toCourtOwners(@NonNull List<CourtOwnerResponseDto> dtos) {
        List<CourtOwner> owners = new ArrayList<>(dtos.size());
        for (CourtOwnerResponseDto dto : dtos) {
            if (dto == null) {
                throw new IllegalStateException("court owner is missing");
            }
            owners.add(new CourtOwner(
                    required(dto.id, "id"),
                    required(dto.displayName, "display_name"),
                    required(dto.email, "email")));
        }
        return Collections.unmodifiableList(owners);
    }

    @NonNull
    public static List<ManagedCourtUnit> toManagedCourtUnits(@NonNull List<ManagedCourtUnitResponseDto> dtos) {
        List<ManagedCourtUnit> sports = new ArrayList<>(dtos.size());
        for (ManagedCourtUnitResponseDto dto : dtos) {
            sports.add(toManagedCourtUnit(dto));
        }
        return Collections.unmodifiableList(sports);
    }

    @NonNull
    public static ManagedCourtUnit toManagedCourtUnit(@Nullable ManagedCourtUnitResponseDto dto) {
        if (dto == null || dto.sport == null || dto.sport.isActive == null
                || dto.pricePerHour == null || dto.isActive == null) {
            throw new IllegalStateException("court unit is incomplete");
        }
        return new ManagedCourtUnit(
                required(dto.id, "id"),
                required(dto.name, "name"),
                new Sport(required(dto.sport.id, "sport.id"), required(dto.sport.name, "sport.name"),
                        required(dto.sport.slug, "sport.slug")),
                dto.sport.isActive,
                dto.pricePerHour,
                required(dto.currency, "currency"),
                dto.isActive);
    }

    @NonNull
    public static List<ManagedOperatingHour> toManagedOperatingHours(
            @NonNull List<ManagedOperatingHourResponseDto> dtos) {
        List<ManagedOperatingHour> hours = new ArrayList<>(dtos.size());
        for (ManagedOperatingHourResponseDto dto : dtos) {
            hours.add(toManagedOperatingHour(dto));
        }
        return Collections.unmodifiableList(hours);
    }

    @NonNull
    public static ManagedOperatingHour toManagedOperatingHour(@Nullable ManagedOperatingHourResponseDto dto) {
        if (dto == null || dto.dayOfWeek == null) {
            throw new IllegalStateException("operating hour is incomplete");
        }
        return new ManagedOperatingHour(
                required(dto.id, "id"),
                toWeekday(dto.dayOfWeek),
                localTime(dto.opensAt, "opens_at"),
                localTime(dto.closesAt, "closes_at"));
    }

    /** Snake_case CourtStatus name the backend accepts. */
    @NonNull
    public static String toApiValue(@NonNull CourtStatus status) {
        switch (status) {
            case ACTIVE:
                return "active";
            case INACTIVE:
                return "inactive";
            default:
                throw new IllegalArgumentException("unmapped court status");
        }
    }

    /** Backend day numbers: 0 = Sunday ... 6 = Saturday. */
    @NonNull
    public static Weekday toWeekday(int dayOfWeek) {
        Weekday[] days = Weekday.values();
        if (dayOfWeek < 0 || dayOfWeek >= days.length) {
            throw new IllegalStateException("unknown day of week");
        }
        return days[dayOfWeek];
    }

    @NonNull
    public static List<Booking> toBookings(@NonNull List<BookingResponseDto> dtos) {
        List<Booking> bookings = new ArrayList<>(dtos.size());
        for (BookingResponseDto dto : dtos) {
            bookings.add(toBooking(dto));
        }
        return Collections.unmodifiableList(bookings);
    }

    @NonNull
    public static Booking toBooking(@Nullable BookingResponseDto dto) {
        if (dto == null || dto.sport == null || dto.totalPrice == null) {
            throw new IllegalStateException("booking is incomplete");
        }
        String localDate = required(dto.localDate, "local_date");
        if (!LOCAL_DATE.matcher(localDate).matches()) {
            throw new IllegalStateException("local_date is not yyyy-MM-dd");
        }
        return new Booking(
                required(dto.id, "id"),
                required(dto.courtId, "court_id"),
                required(dto.courtUnitId, "court_unit_id"),
                required(dto.courtUnitName, "court_unit_name"),
                new Sport(required(dto.sport.id, "sport.id"), required(dto.sport.name, "sport.name"),
                        required(dto.sport.slug, "sport.slug")),
                UtcTimestamps.parse(dto.startsAtUtc),
                UtcTimestamps.parse(dto.endsAtUtc),
                required(dto.timeZoneId, "time_zone_id"),
                localDate,
                localTime(dto.localStartTime, "local_start_time"),
                localTime(dto.localEndTime, "local_end_time"),
                toBookingStatus(dto.status),
                dto.totalPrice,
                required(dto.currency, "currency"),
                dto.holdExpiresAtUtc == null ? null : UtcTimestamps.parse(dto.holdExpiresAtUtc),
                dto.cancellationReason,
                dto.cancelledAtUtc == null ? null : UtcTimestamps.parse(dto.cancelledAtUtc),
                UtcTimestamps.parse(dto.createdAtUtc));
    }

    // BookingStatus values are serialized as snake_case names.
    @NonNull
    static BookingStatus toBookingStatus(@Nullable String status) {
        if (status == null) {
            return BookingStatus.UNKNOWN;
        }
        switch (status) {
            case "pending":
                return BookingStatus.PENDING;
            case "confirmed":
                return BookingStatus.CONFIRMED;
            case "cancelled":
                return BookingStatus.CANCELLED;
            case "completed":
                return BookingStatus.COMPLETED;
            case "no_show":
                return BookingStatus.NO_SHOW;
            default:
                return BookingStatus.UNKNOWN;
        }
    }

    // CourtStatus values are serialized as snake_case names.
    @NonNull
    static CourtStatus toCourtStatus(@Nullable String status) {
        if ("active".equals(status)) {
            return CourtStatus.ACTIVE;
        }
        if ("inactive".equals(status)) {
            return CourtStatus.INACTIVE;
        }
        return CourtStatus.UNKNOWN;
    }

    private static String localTime(@Nullable String value, String field) {
        if (value == null || !LOCAL_TIME.matcher(value).matches()) {
            throw new IllegalStateException(field + " is not HH:mm");
        }
        return value;
    }

    // Role names are the backend's UserRole member names.
    @NonNull
    static UserRole toUserRole(@Nullable String role) {
        if ("User".equals(role)) {
            return UserRole.USER;
        }
        if ("CourtOwner".equals(role)) {
            return UserRole.COURT_OWNER;
        }
        if ("Admin".equals(role)) {
            return UserRole.ADMIN;
        }
        return UserRole.UNKNOWN;
    }

    // Enum values are serialized snake_case by the backend.
    @NonNull
    static UserStatus toUserStatus(@Nullable String status) {
        if ("active".equals(status)) {
            return UserStatus.ACTIVE;
        }
        if ("suspended".equals(status)) {
            return UserStatus.SUSPENDED;
        }
        return UserStatus.UNKNOWN;
    }

    private static String required(@Nullable String value, String field) {
        if (value == null) {
            throw new IllegalStateException(field + " is missing");
        }
        return value;
    }
}
