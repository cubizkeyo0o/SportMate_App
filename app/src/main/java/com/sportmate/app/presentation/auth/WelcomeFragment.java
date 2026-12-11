package com.sportmate.app.presentation.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.sportmate.app.R;
import com.sportmate.app.databinding.FragmentWelcomeBinding;
import com.sportmate.app.presentation.session.PendingBooking;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/** Entry point of the auth flow: sign in, create an account, or look around as a guest. */
@AndroidEntryPoint
public final class WelcomeFragment extends Fragment {
    @Inject
    PendingBooking pendingBooking;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        FragmentWelcomeBinding binding = FragmentWelcomeBinding.inflate(inflater, container, false);
        binding.loginButton.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_welcome_to_login));
        binding.registerButton.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_welcome_to_register));
        binding.browseCourtsButton.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_welcome_to_courts));
        binding.browseGamesButton.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_welcome_to_play_requests));
        return binding.getRoot();
    }

    // Back on Welcome means the guest left the booking they chose; signing in from here starts fresh.
    @Override
    public void onResume() {
        super.onResume();
        pendingBooking.clear();
    }
}
