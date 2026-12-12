package com.unihelper.app.ui.reviews;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.unihelper.app.R;
import com.unihelper.app.data.model.ReviewItem;
import java.util.ArrayList;
import java.util.List;

public class ReviewsAdapter extends RecyclerView.Adapter<ReviewsAdapter.VH> {
    private final List<ReviewItem> items = new ArrayList<>();

    public void setItems(List<ReviewItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_review, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ReviewItem r = items.get(position);
        String target = "teacher".equals(r.targetType)
                ? "Преподаватель: " + r.teacherName + " (" + r.university + ")"
                : "Учебное заведение: " + r.university;
        h.tvTarget.setText(target);
        h.tvRatingAuthor.setText("Оценка: " + r.rating + "/5 • Автор: " + r.authorName);
        h.tvComment.setText(r.comment);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTarget, tvRatingAuthor, tvComment;
        VH(@NonNull View v) {
            super(v);
            tvTarget = v.findViewById(R.id.tvReviewTarget);
            tvRatingAuthor = v.findViewById(R.id.tvReviewRatingAuthor);
            tvComment = v.findViewById(R.id.tvReviewComment);
        }
    }
}