package com.unihelper.app.ui.schedule;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.unihelper.app.R;
import com.unihelper.app.data.model.ScheduleItem;
import java.util.ArrayList;
import java.util.List;

public class ScheduleAdapter extends RecyclerView.Adapter<ScheduleAdapter.VH> {
    private final List<ScheduleItem> items = new ArrayList<>();

    public void setItems(List<ScheduleItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_schedule, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        ScheduleItem s = items.get(position);
        holder.tvDayPair.setText(s.getDayTitle() + " • " + s.pairNumber + " пара (" + s.startTime + "–" + s.endTime + ") [" + s.weekType + "]");
        holder.tvSubject.setText(s.subject + " (" + s.lessonType + ")");
        holder.tvTeacherRoom.setText("Преп.: " + s.teacherName + " • Ауд. " + s.room);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvDayPair, tvSubject, tvTeacherRoom;
        VH(@NonNull View itemView) {
            super(itemView);
            tvDayPair = itemView.findViewById(R.id.tvDayPair);
            tvSubject = itemView.findViewById(R.id.tvSubject);
            tvTeacherRoom = itemView.findViewById(R.id.tvTeacherRoom);
        }
    }
}