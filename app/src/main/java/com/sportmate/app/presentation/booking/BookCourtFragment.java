package com.sportmate.app.presentation.booking;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.os.ConfigurationCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentBookCourtBinding;
import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.domain.model.CourtAvailability;
import com.sportmate.app.domain.model.CourtSlots;
import com.sportmate.app.domain.model.Slot;
import com.sportmate.app.domain.model.SlotStatus;
import com.sportmate.app.domain.model.Sport;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.Event;
import com.sportmate.app.presentation.common.MoneyFormats;
import com.sportmate.app.presentation.common.SportIcons;
import com.sportmate.app.presentation.common.UiState;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * The slot grid. Rows are courts, columns are 30-minute slots in each court's local time. Free
 * slots next to each other on one court can be selected; the bar at the bottom shows the choice and
 * its total, and continues to the summary.
 */
@AndroidEntryPoint
public final class BookCourtFragment extends Fragment {
    private FragmentBookCourtBinding binding;
    private BookCourtViewModel viewModel;
    /** Cell views by court row and slot index, to repaint the selection without rebuilding. */
    private final List<List<TextView>> cells = new ArrayList<>();
    private final List<CourtSlots> rows = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBookCourtBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(BookCourtViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_refresh) {
                viewModel.refresh();
                return true;
            }
            return false;
        });
        binding.retryButton.setOnClickListener(v -> viewModel.retry());
        binding.clearButton.setOnClickListener(v -> viewModel.clearSelection());
        binding.continueButton.setOnClickListener(v -> viewModel.continueToSummary());
        binding.sportChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            View chip = group.findViewById(checkedIds.get(0));
            if (chip != null && chip.getTag() instanceof String) {
                viewModel.selectSport((String) chip.getTag());
            }
        });
        buildDateStrip();

        viewModel.getSports().observe(getViewLifecycleOwner(), this::renderSports);
        viewModel.getSportId().observe(getViewLifecycleOwner(), this::renderSportChoice);
        viewModel.getDate().observe(getViewLifecycleOwner(), this::renderDateChoice);
        viewModel.getAvailability().observe(getViewLifecycleOwner(), this::renderAvailability);
        viewModel.getSelection().observe(getViewLifecycleOwner(), selection -> paintCells());
        viewModel.getChoice().observe(getViewLifecycleOwner(), this::renderChoice);
        viewModel.getShowSummary().observe(getViewLifecycleOwner(), this::openSummary);
    }

    // ----- Sports and days -----

    private void renderSports(UiState<List<Sport>> state) {
        if (state.getStatus() != UiState.Status.SUCCESS) {
            showState(state.getStatus(), state.getError(), null);
            return;
        }
        List<Sport> sports = state.getData();
        binding.sportChips.removeAllViews();
        for (Sport sport : sports) {
            Chip chip = new Chip(requireContext());
            chip.setId(View.generateViewId());
            chip.setTag(sport.getId());
            chip.setText(sport.getName());
            chip.setCheckable(true);
            chip.setCheckedIconVisible(false);
            chip.setChipIconResource(SportIcons.forSlug(sport.getSlug()));
            chip.setChipIconTint(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.sm_court)));
            chip.setChipIconVisible(true);
            binding.sportChips.addView(chip);
        }
        renderSportChoice(viewModel.getSportId().getValue());
        if (sports.isEmpty()) {
            showState(UiState.Status.SUCCESS, null, getString(R.string.booking_no_sports));
        }
    }

    private void renderSportChoice(@Nullable String sportId) {
        for (int i = 0; i < binding.sportChips.getChildCount(); i++) {
            View child = binding.sportChips.getChildAt(i);
            if (child instanceof Chip && child.getTag() != null && child.getTag().equals(sportId)
                    && !((Chip) child).isChecked()) {
                ((Chip) child).setChecked(true);
            }
        }
    }

    private void buildDateStrip() {
        binding.dateStrip.removeAllViews();
        Locale locale = locale();
        SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        parser.setTimeZone(TimeZone.getTimeZone("UTC"));
        SimpleDateFormat weekday = new SimpleDateFormat("EEE", locale);
        weekday.setTimeZone(TimeZone.getTimeZone("UTC"));
        SimpleDateFormat dayMonth = new SimpleDateFormat("dd/MM", locale);
        dayMonth.setTimeZone(TimeZone.getTimeZone("UTC"));
        List<String> dates = viewModel.getDates();
        int width = getResources().getDimensionPixelSize(R.dimen.date_chip_width);
        int gap = getResources().getDimensionPixelSize(R.dimen.spacing_sm);
        for (int i = 0; i < dates.size(); i++) {
            String date = dates.get(i);
            Date day;
            try {
                day = parser.parse(date);
            } catch (ParseException e) {
                continue;
            }
            TextView item = new TextView(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginEnd(gap);
            item.setLayoutParams(params);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, gap, 0, gap);
            item.setBackgroundResource(R.drawable.bg_date_chip);
            item.setTextColor(ContextCompat.getColorStateList(requireContext(), R.color.selector_date_chip_text));
            String top = i == 0 ? getString(R.string.booking_today) : weekday.format(day);
            item.setText(getString(R.string.booking_date_chip, top, dayMonth.format(day)));
            item.setContentDescription(BookingFormats.date(date, java.text.DateFormat.FULL, locale));
            item.setTag(date);
            item.setOnClickListener(v -> viewModel.selectDate(date));
            binding.dateStrip.addView(item);
        }
    }

    private void renderDateChoice(@Nullable String date) {
        for (int i = 0; i < binding.dateStrip.getChildCount(); i++) {
            View child = binding.dateStrip.getChildAt(i);
            child.setSelected(child.getTag() != null && child.getTag().equals(date));
        }
    }

    // ----- Grid -----

    private void renderAvailability(UiState<CourtAvailability> state) {
        CourtAvailability data = state.getData();
        if (state.getStatus() != UiState.Status.SUCCESS || data == null) {
            showState(state.getStatus(), state.getError(), null);
            return;
        }
        if (data.getCourts().isEmpty()) {
            showState(UiState.Status.SUCCESS, null, getString(viewModel.getCourtId() == null
                    ? R.string.booking_grid_empty : R.string.booking_grid_court_empty));
            return;
        }
        if (viewModel.getCourtId() != null) {
            binding.toolbar.setSubtitle(data.getCourts().get(0).getCourt().getName());
        }
        showState(UiState.Status.SUCCESS, null, null);
        buildGrid(data);
    }

    /** Shows one of progress, error, empty message or grid. */
    private void showState(UiState.Status status, @Nullable AppError error, @Nullable String empty) {
        boolean grid = status == UiState.Status.SUCCESS && empty == null;
        binding.progress.setVisibility(status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorGroup.setVisibility(status == UiState.Status.ERROR ? View.VISIBLE : View.GONE);
        binding.emptyMessage.setVisibility(empty != null ? View.VISIBLE : View.GONE);
        binding.gridScroll.setVisibility(grid ? View.VISIBLE : View.GONE);
        if (empty != null) {
            binding.emptyMessage.setText(empty);
        }
        if (error != null) {
            binding.errorMessage.setText(ErrorMessages.resolve(requireContext(), error));
        }
    }

    private void buildGrid(CourtAvailability data) {
        binding.courtColumn.removeAllViews();
        binding.slotRows.removeAllViews();
        cells.clear();
        rows.clear();
        int cellWidth = getResources().getDimensionPixelSize(R.dimen.slot_cell_width);
        int cellHeight = getResources().getDimensionPixelSize(R.dimen.slot_cell_height);
        int gap = getResources().getDimensionPixelSize(R.dimen.slot_cell_gap);
        int headerHeight = getResources().getDimensionPixelSize(R.dimen.spacing_lg);

        // Time header: the longest row decides the columns (courts share one day's columns).
        List<Slot> columns = new ArrayList<>();
        for (CourtSlots court : data.getCourts()) {
            if (court.getSlots().size() > columns.size()) {
                columns = court.getSlots();
            }
        }
        View corner = new View(requireContext());
        corner.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, headerHeight));
        binding.courtColumn.addView(corner);
        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        for (Slot slot : columns) {
            TextView label = new TextView(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(cellWidth + gap, headerHeight);
            label.setLayoutParams(params);
            label.setGravity(Gravity.START | Gravity.BOTTOM);
            label.setTextAppearance(R.style.TextAppearance_SportMate_Label);
            // Label whole hours only; the half-hour column stays blank to keep the header readable.
            label.setText(slot.getStartTime().endsWith(":00") ? slot.getStartTime() : "");
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            header.addView(label);
        }
        binding.slotRows.addView(header);

        for (CourtSlots court : data.getCourts()) {
            TextView name = new TextView(requireContext());
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cellHeight + gap);
            name.setLayoutParams(nameParams);
            name.setGravity(Gravity.CENTER_VERTICAL);
            name.setPaddingRelative(0, 0, gap * 2, gap);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setTextAppearance(R.style.TextAppearance_SportMate_LabelLarge);
            name.setText(court.getSlots().isEmpty()
                    ? getString(R.string.booking_court_name_closed, court.getCourt().getName())
                    : court.getCourt().getName());
            binding.courtColumn.addView(name);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, cellHeight + gap));
            List<TextView> rowCells = new ArrayList<>();
            List<Slot> slots = court.getSlots();
            for (int i = 0; i < slots.size(); i++) {
                TextView cell = new TextView(requireContext());
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(cellWidth, cellHeight);
                params.setMarginEnd(gap);
                cell.setLayoutParams(params);
                int index = i;
                String courtSportId = court.getCourtSportId();
                cell.setOnClickListener(v -> viewModel.tapSlot(courtSportId, index));
                row.addView(cell);
                rowCells.add(cell);
            }
            binding.slotRows.addView(row);
            cells.add(rowCells);
            rows.add(court);
        }
        paintCells();
    }

    private void paintCells() {
        if (binding == null) {
            return;
        }
        SlotSelection selection = viewModel.getSelection().getValue();
        Locale locale = locale();
        for (int r = 0; r < rows.size() && r < cells.size(); r++) {
            CourtSlots court = rows.get(r);
            List<Slot> slots = court.getSlots();
            List<TextView> rowCells = cells.get(r);
            for (int i = 0; i < slots.size() && i < rowCells.size(); i++) {
                Slot slot = slots.get(i);
                TextView cell = rowCells.get(i);
                boolean selected = selection != null && selection.contains(court.getCourtSportId(), i);
                String name = court.getCourt().getName();
                int background;
                String description;
                if (selected) {
                    background = R.drawable.bg_slot_selected;
                    description = getString(R.string.booking_slot_selected, name, slot.getStartTime(), slot.getEndTime());
                } else if (slot.getStatus() == SlotStatus.FREE) {
                    background = R.drawable.bg_slot_free;
                    description = getString(R.string.booking_slot_free, name, slot.getStartTime(), slot.getEndTime(),
                            MoneyFormats.amount(slot.getPricePerHour(), court.getCurrency(), locale),
                            court.getCurrency());
                } else if (slot.getStatus() == SlotStatus.BOOKED) {
                    background = R.drawable.bg_slot_booked;
                    description = getString(R.string.booking_slot_booked, name, slot.getStartTime(), slot.getEndTime());
                } else {
                    background = R.drawable.bg_slot_unavailable;
                    description = getString(R.string.booking_slot_unavailable, name, slot.getStartTime(),
                            slot.getEndTime());
                }
                cell.setBackgroundResource(background);
                cell.setContentDescription(description);
                cell.setClickable(slot.isFree());
                cell.setFocusable(slot.isFree());
            }
        }
    }

    // ----- Selection -----

    private void renderChoice(@Nullable BookCourtViewModel.Choice choice) {
        binding.continueButton.setEnabled(choice != null);
        binding.clearButton.setVisibility(choice == null ? View.GONE : View.VISIBLE);
        binding.choiceTotal.setVisibility(choice == null ? View.GONE : View.VISIBLE);
        if (choice == null) {
            binding.choiceText.setText(R.string.booking_choice_none);
            return;
        }
        binding.choiceText.setText(getString(R.string.booking_choice,
                choice.court.getCourt().getName(), choice.startTime(), choice.endTime()));
        binding.choiceTotal.setText(getString(R.string.booking_choice_total,
                MoneyFormats.amount(choice.total, choice.court.getCurrency(), locale()), choice.court.getCurrency()));
    }

    private void openSummary(Event<BookCourtViewModel.Choice> event) {
        BookCourtViewModel.Choice choice = event.getContentIfNotHandled();
        if (choice == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(BookingSummaryViewModel.ARG_COURT_ID, choice.court.getCourt().getId());
        args.putString(BookingSummaryViewModel.ARG_COURT_SPORT_ID, choice.court.getCourtSportId());
        args.putString(BookingSummaryViewModel.ARG_DATE, choice.date);
        args.putString(BookingSummaryViewModel.ARG_START_TIME, choice.startTime());
        args.putString(BookingSummaryViewModel.ARG_END_TIME, choice.endTime());
        NavHostFragment.findNavController(this).navigate(R.id.action_book_court_to_summary, args);
    }

    private Locale locale() {
        return ConfigurationCompat.getLocales(getResources().getConfiguration()).get(0);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cells.clear();
        rows.clear();
        binding = null;
    }
}
